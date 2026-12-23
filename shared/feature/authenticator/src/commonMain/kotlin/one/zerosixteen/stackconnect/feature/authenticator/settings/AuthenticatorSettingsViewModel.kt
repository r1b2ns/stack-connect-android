package one.zerosixteen.stackconnect.feature.authenticator.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore

@Immutable
data class AuthenticatorSettingsState(val hidesCodes: Boolean = false, val groupsByLinkedAccount: Boolean = true)

class AuthenticatorSettingsViewModel(private val preferences: PreferenceStore) : ViewModel() {
    /** `null` until they are read, so that no switch moves by itself. */
    val state: StateFlow<AuthenticatorSettingsState?> = combine(
        preferences.observe(PreferenceKeys.authenticatorHideCodes),
        preferences.observe(PreferenceKeys.authenticatorGroupByLinkedAccount),
        ::AuthenticatorSettingsState,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setHidesCodes(isOn: Boolean) {
        viewModelScope.launch { preferences.set(PreferenceKeys.authenticatorHideCodes, isOn) }
    }

    fun setGroupsByLinkedAccount(isOn: Boolean) {
        viewModelScope.launch { preferences.set(PreferenceKeys.authenticatorGroupByLinkedAccount, isOn) }
    }
}
