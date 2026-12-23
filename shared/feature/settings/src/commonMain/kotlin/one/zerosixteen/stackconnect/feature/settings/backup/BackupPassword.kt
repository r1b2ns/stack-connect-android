package one.zerosixteen.stackconnect.feature.settings.backup

import one.zerosixteen.stackconnect.core.designsystem.component.PasswordStrength
import one.zerosixteen.stackconnect.core.resources.password

/** `null` without a password. A weak one is allowed: the user decides, the meter only tells. */
internal fun passwordStrength(password: CharSequence): PasswordStrength? {
    val kinds = password
        .map {
            when {
                it.isLowerCase() -> 'a'
                it.isUpperCase() -> 'A'
                it.isDigit() -> '0'
                else -> '.'
            }
        }.distinct()
        .size
    return when {
        password.isEmpty() -> null
        password.length >= LONG && kinds >= 3 -> PasswordStrength.STRONG
        password.length >= FAIR && kinds >= 2 -> PasswordStrength.FAIR
        password.length >= VERY_LONG -> PasswordStrength.STRONG
        else -> PasswordStrength.WEAK
    }
}

private const val FAIR = 12
private const val LONG = 16
private const val VERY_LONG = 20
