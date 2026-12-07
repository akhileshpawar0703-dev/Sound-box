package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.SoundboxSettings
import com.example.domain.SpeechPhraseFormatter
import com.example.model.SoundboxLanguage
import com.example.model.VolumeLevel
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class SoundboxAnnouncer(private val context: Context) {

  private data class AnnouncementRequest(
    val phrase: String,
    /** English wording, used when the phone has no voice installed for [language]. */
    val fallbackPhrase: String,
    val language: SoundboxLanguage,
    val volume: VolumeLevel,
    val speechRate: Float,
    val chimeEnabled: Boolean,
    val repeat: Boolean,
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val queue = Channel<AnnouncementRequest>(Channel.UNLIMITED)

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private val _ttsReady = MutableStateFlow(false)
  val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

  @Volatile private var tts: TextToSpeech? = null
  private var activeFocusRequest: AudioFocusRequest? = null
  @Volatile private var activeUtteranceDeferred: CompletableDeferred<Unit>? = null

  // Only the callback for the sentence being spoken may finish it. When one sentence replaces
  // another, Android also reports the old one as stopped, which must not end the new one early.
  @Volatile private var activeUtteranceId: String? = null

  // Raised by stop(), so an announcement that is already under way (its repeat, its second
  // sentence) gives up instead of carrying on after the merchant pressed mute.
  @Volatile private var stopGeneration = 0

  private val initInFlight = AtomicBoolean(false)
  private val mainHandler = Handler(Looper.getMainLooper())

  init {
    initTts()
    scope.launch {
      for (request in queue) {
        processAnnouncement(request)
      }
    }
  }

  /**
   * Starts the voice engine. It is created on the main thread so that its "ready" callback can
   * never arrive before the engine has been stored. If the engine fails to start (common right
   * after the phone boots), it is dropped so that the next announcement tries again; before this,
   * a single failure left the soundbox silent until the app was restarted.
   */
  private fun initTts() {
    if (!initInFlight.compareAndSet(false, true)) return
    mainHandler.post {
      var created: TextToSpeech? = null
      created =
        TextToSpeech(context.applicationContext) { status ->
          val engine = created
          initInFlight.set(false)
          if (status == TextToSpeech.SUCCESS && engine != null) {
            configureEngine(engine)
            tts = engine
            _ttsReady.value = true
          } else {
            runCatching { engine?.shutdown() }
            tts = null
            _ttsReady.value = false
          }
        }
    }
  }

  private fun configureEngine(engine: TextToSpeech) {
    engine.setAudioAttributes(
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build(),
    )
    engine.setSpeechRate(0.92f)
    engine.setOnUtteranceProgressListener(
      object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
          if (utteranceId == activeUtteranceId) _isSpeaking.value = true
        }

        override fun onDone(utteranceId: String?) = finishUtterance(utteranceId)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finishUtterance(utteranceId)

        override fun onError(utteranceId: String?, errorCode: Int) = finishUtterance(utteranceId)

        override fun onStop(utteranceId: String?, interrupted: Boolean) = finishUtterance(utteranceId)
      },
    )
  }

  private fun finishUtterance(utteranceId: String?) {
    if (utteranceId != null && utteranceId == activeUtteranceId) {
      activeUtteranceDeferred?.complete(Unit)
    }
  }

  /** Drops a voice engine that stopped working, so the next announcement starts a fresh one. */
  private fun resetEngine() {
    val broken = tts
    tts = null
    _ttsReady.value = false
    runCatching { broken?.shutdown() }
  }

  fun announcePayment(
    amount: Double,
    language: SoundboxLanguage,
    volume: VolumeLevel,
    speechRate: Float = 0.92f,
    chimeEnabled: Boolean,
    vibrateEnabled: Boolean,
    repeat: Boolean = false,
    appName: String? = null,
    bigPayment: Boolean = false,
    thankYou: String? = null,
  ) {
    if (vibrateEnabled) {
      triggerHapticPulse()
    }
    queue.trySend(
      AnnouncementRequest(
        phrase = SpeechPhraseFormatter.formatAnnouncement(amount, language, appName, bigPayment, thankYou),
        // The thank-you line is written in the merchant's own language, so the English fallback
        // leaves it out rather than have an English voice mangle it.
        fallbackPhrase = SpeechPhraseFormatter.formatAnnouncement(amount, SoundboxLanguage.EN, appName, bigPayment),
        language = language,
        volume = volume,
        speechRate = speechRate,
        chimeEnabled = chimeEnabled,
        repeat = repeat,
      ),
    )
  }

  /** Announces a payment using the merchant's saved voice settings. */
  fun announcePayment(amount: Double, settings: SoundboxSettings, appName: String? = null) {
    announcePayment(
      amount = amount,
      language = settings.language,
      volume = settings.volumeLevel,
      speechRate = settings.speechSpeed.rate,
      chimeEnabled = settings.chimeEnabled,
      vibrateEnabled = settings.vibrateEnabled,
      repeat = settings.repeatAnnouncement,
      appName = if (settings.announceApp) appName else null,
      bigPayment = settings.isBigPayment(amount),
      thankYou = settings.thankYouMessage.takeIf { it.isNotBlank() },
    )
  }

  /** Speaks today's collection and payment count, like the "total" key on a soundbox. */
  fun announceDailyTotal(total: Double, count: Int, settings: SoundboxSettings) {
    queue.trySend(
      AnnouncementRequest(
        phrase = SpeechPhraseFormatter.formatDailyTotal(total, count, settings.language),
        fallbackPhrase = SpeechPhraseFormatter.formatDailyTotal(total, count, SoundboxLanguage.EN),
        language = settings.language,
        volume = settings.volumeLevel,
        speechRate = settings.speechSpeed.rate,
        chimeEnabled = false,
        repeat = false,
      ),
    )
  }

  private suspend fun processAnnouncement(request: AnnouncementRequest) {
    val generation = stopGeneration
    val cancelled = { stopGeneration != generation }
    requestAudioFocus()
    _isSpeaking.value = true
    try {
      if (request.chimeEnabled) {
        playChimeBell(request.volume.gain)
        delay(80)
      }
      if (cancelled()) return
      val times = if (request.repeat) 2 else 1
      for (index in 0 until times) {
        if (cancelled()) return
        if (index > 0) delay(700)
        if (cancelled()) return
        speakOnce(request)
      }
    } finally {
      activeUtteranceDeferred = null
      activeUtteranceId = null
      _isSpeaking.value = false
      abandonFocus()
    }
  }

  /**
   * Speaks the request once. When the system starts the app just to deliver a payment
   * notification, the voice engine can take several seconds to load, and right after a reboot it
   * can fail to start at all, so this waits for it (restarting it if needed) before giving up.
   */
  private suspend fun speakOnce(request: AnnouncementRequest) {
    repeat(2) {
      withTimeoutOrNull(10_000L) {
        while (!_ttsReady.value) {
          if (tts == null) initTts()
          delay(250)
        }
      }
      val done = speakTextAndAwait(request)
      if (done != null) {
        withTimeoutOrNull(15_000L) { done.await() }
        return
      }
      // The engine refused the text; it may have died, so start a fresh one and try once more.
      resetEngine()
    }
  }

  fun stop() {
    stopGeneration++
    while (queue.tryReceive().isSuccess) {
      // Drain pending announcements
    }
    activeUtteranceDeferred?.complete(Unit)
    activeUtteranceDeferred = null
    try {
      tts?.stop()
    } catch (_: Throwable) {
    }
    _isSpeaking.value = false
    abandonFocus()
  }

  fun isLanguageAvailable(language: SoundboxLanguage): Boolean {
    val engine = tts ?: return false
    val result = engine.isLanguageAvailable(language.toLocale())
    return result >= TextToSpeech.LANG_AVAILABLE
  }

  private fun speakTextAndAwait(request: AnnouncementRequest): CompletableDeferred<Unit>? {
    val engine = tts
    if (engine == null || !_ttsReady.value) {
      return null
    }
    val gain = request.volume.gain
    val speechRate = request.speechRate

    val targetLocale = request.language.toLocale()
    val voiceInstalled = engine.isLanguageAvailable(targetLocale) >= TextToSpeech.LANG_AVAILABLE
    // An English voice cannot read Hindi or Tamil script; it stays silent or spells it out.
    // If the chosen voice is missing, speak the English wording instead.
    val text = if (voiceInstalled) request.phrase else request.fallbackPhrase
    val chosenLocale =
      when {
        voiceInstalled -> targetLocale
        engine.isLanguageAvailable(Locale.forLanguageTag("en-IN")) >= TextToSpeech.LANG_AVAILABLE ->
          Locale.forLanguageTag("en-IN")
        else -> Locale.ENGLISH
      }

    engine.language = chosenLocale
    engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.5f))

    val params =
      Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, gain.coerceIn(0.1f, 1.0f))
      }

    val deferred = CompletableDeferred<Unit>()
    val utteranceId = UUID.randomUUID().toString()
    activeUtteranceDeferred = deferred
    activeUtteranceId = utteranceId
    val speakResult = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    return if (speakResult == TextToSpeech.ERROR) {
      activeUtteranceDeferred = null
      activeUtteranceId = null
      null
    } else {
      deferred
    }
  }

  private suspend fun playChimeBell(gain: Float) {
    var track: AudioTrack? = null
    try {
      val sampleRate = 22050
      val noteDurationMs = 150
      val samplesPerNote = (sampleRate * noteDurationMs) / 1000
      val totalSamples = samplesPerNote * 2
      val pcm = ShortArray(totalSamples)

      // Crisp merchant two-tone chime: E5 (659.25 Hz) -> A5 (880.0 Hz)
      val freqs = doubleArrayOf(659.25, 880.0)
      for (noteIdx in 0..1) {
        val freq = freqs[noteIdx]
        val offset = noteIdx * samplesPerNote
        for (i in 0 until samplesPerNote) {
          val t = i.toDouble() / sampleRate
          val attack = (i / (sampleRate * 0.008)).coerceAtMost(1.0)
          val decay = exp(-12.0 * t)
          val sample = sin(2.0 * PI * freq * t) * attack * decay * 0.45 * gain
          pcm[offset + i] =
            (sample * Short.MAX_VALUE)
              .toInt()
              .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              .toShort()
        }
      }

      val bufferSize = pcm.size * 2
      track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build(),
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build(),
          )
          .setBufferSizeInBytes(bufferSize)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

      track.write(pcm, 0, pcm.size)
      track.play()
      delay((noteDurationMs * 2 + 20).toLong())
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Throwable) {
      // Ignore audio hardware limitations on headless test environments
    } finally {
      runCatching {
        track?.stop()
        track?.release()
      }
    }
  }

  private fun triggerHapticPulse() {
    try {
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
          vm?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

      if (!vibrator.hasVibrator()) return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val timings = longArrayOf(0, 60, 70, 90)
        val amplitudes = intArrayOf(0, 180, 0, 230)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(longArrayOf(0, 60, 70, 90), -1)
      }
    } catch (_: Throwable) {
    }
  }

  private fun requestAudioFocus() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req =
          AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
            )
            .build()
        activeFocusRequest = req
        audioManager.requestAudioFocus(req)
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          null,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    } catch (_: Throwable) {
    }
  }

  private fun abandonFocus() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activeFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        activeFocusRequest = null
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(null)
      }
    } catch (_: Throwable) {
    }
  }

  fun shutdown() {
    stop()
    queue.close()
    try {
      tts?.shutdown()
    } catch (_: Throwable) {
    }
  }
}
