package com.example.core.security

data class ValidationResult(val isValid: Boolean, val errorAr: String? = null) {
    companion object {
        val Ok = ValidationResult(true)
        fun Error(msg: String) = ValidationResult(false, msg)
    }
}

object InputValidator {
    private val emailRegex = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val usernameRegex = Regex("^[a-zA-Z0-9_]{3,24}$")
    private val phoneRegex = Regex("^\\+?[0-9]{8,15}$")

    fun validateName(name: String): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.length < 2 -> ValidationResult.Error("يرجى إدخال الاسم الكامل (حرفان على الأقل).")
            trimmed.length > 80 -> ValidationResult.Error("الاسم طويل جداً.")
            else -> ValidationResult.Ok
        }
    }

    fun validateUsername(username: String): ValidationResult {
        val trimmed = username.trim()
        return if (usernameRegex.matches(trimmed)) {
            ValidationResult.Ok
        } else {
            ValidationResult.Error("اسم المستخدم: 3–24 حرفاً إنجليزياً أو رقماً أو _ فقط.")
        }
    }

    fun validateEmail(email: String): ValidationResult {
        val trimmed = email.trim()
        return if (emailRegex.matches(trimmed)) {
            ValidationResult.Ok
        } else {
            ValidationResult.Error("صيغة البريد الإلكتروني غير صحيحة.")
        }
    }

    fun validatePhone(phone: String): ValidationResult {
        val normalized = phone.trim().replace(" ", "").replace("-", "")
        return if (phoneRegex.matches(normalized)) {
            ValidationResult.Ok
        } else {
            ValidationResult.Error("أدخل رقم هاتف صالحاً (8–15 رقماً، يمكن البدء بـ +).")
        }
    }

    fun validatePassword(password: String): ValidationResult {
        return when {
            password.length < 8 -> ValidationResult.Error("كلمة المرور يجب أن تكون 8 أحرف على الأقل.")
            password.length > 128 -> ValidationResult.Error("كلمة المرور طويلة جداً.")
            !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
                ValidationResult.Error("كلمة المرور يجب أن تحتوي على أحرف وأرقام معاً.")
            else -> ValidationResult.Ok
        }
    }

    fun validateIdentifier(identifier: String): ValidationResult {
        val trimmed = identifier.trim()
        return if (trimmed.length >= 3) {
            ValidationResult.Ok
        } else {
            ValidationResult.Error("أدخل اسم المستخدم أو البريد الإلكتروني أو رقم الهاتف.")
        }
    }

    fun normalizePhone(phone: String): String = phone.trim().replace(" ", "").replace("-", "")
}
