package com.example.model

/** What kind of shop this is, shown on the profile. Stored as [code]. */
enum class ShopCategory(val code: String, val label: String) {
  GROCERY("grocery", "Grocery"),
  FOOD("food", "Food & restaurant"),
  TEA_SNACKS("tea_snacks", "Tea & snacks"),
  MEDICAL("medical", "Medical"),
  CLOTHING("clothing", "Clothing"),
  ELECTRONICS("electronics", "Electronics"),
  SALON("salon", "Salon & beauty"),
  SERVICES("services", "Services"),
  OTHER("other", "Other");

  companion object {
    fun fromCode(code: String?): ShopCategory = entries.firstOrNull { it.code == code } ?: OTHER
  }
}
