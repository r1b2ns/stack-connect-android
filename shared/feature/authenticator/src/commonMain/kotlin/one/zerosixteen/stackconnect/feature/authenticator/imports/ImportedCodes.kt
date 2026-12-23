package one.zerosixteen.stackconnect.feature.authenticator.imports

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.counter_based_hotp_codes_arent_supported
import one.zerosixteen.stackconnect.core.resources.steam_guard_codes_arent_supported
import one.zerosixteen.stackconnect.core.resources.the_algorithm_isnt_supported
import one.zerosixteen.stackconnect.core.resources.this_code_uses_settings_that_arent
import one.zerosixteen.stackconnect.core.resources.this_entry_couldnt_be_read
import one.zerosixteen.stackconnect.core.resources.this_entry_has_no_valid_setup_key
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode

/** [analyticsValue] is the `kind` of the import events. */
internal enum class ImportSource(val analyticsValue: String) {
    GOOGLE_AUTHENTICATOR("google_authenticator"),
    BITWARDEN("bitwarden"),
}

/** What an export holds: the codes to choose from, and the entries that cannot be used, with the reason. */
internal data class ImportedCodes(val codes: List<NewAuthenticatorCode> = emptyList(), val skipped: List<SkippedEntry> = emptyList()) {
    val isEmpty: Boolean get() = codes.isEmpty() && skipped.isEmpty()

    operator fun plus(other: ImportedCodes) = ImportedCodes(codes + other.codes, skipped + other.skipped)
}

/** @param name empty when the entry has none. */
internal data class SkippedEntry(val name: String, val reason: Reason) {
    sealed interface Reason {
        val text: UiText

        data object CounterBased : Reason {
            override val text = UiText.of(Res.string.counter_based_hotp_codes_arent_supported)
        }

        data class Algorithm(val name: String) : Reason {
            override val text get() = UiText.of(Res.string.the_algorithm_isnt_supported, name)
        }

        data object Settings : Reason {
            override val text = UiText.of(Res.string.this_code_uses_settings_that_arent)
        }

        data object Steam : Reason {
            override val text = UiText.of(Res.string.steam_guard_codes_arent_supported)
        }

        data object NoValidKey : Reason {
            override val text = UiText.of(Res.string.this_entry_has_no_valid_setup_key)
        }

        data object Unreadable : Reason {
            override val text = UiText.of(Res.string.this_entry_couldnt_be_read)
        }
    }
}
