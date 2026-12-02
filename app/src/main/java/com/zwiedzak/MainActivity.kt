package com.zwiedzak

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.zwiedzak.data.auth.AuthTokenManager
import com.zwiedzak.data.network.RetrofitInstance
import com.zwiedzak.data.model.Place
import com.zwiedzak.data.model.TravelGroup
import com.zwiedzak.data.preferences.MapPreferences
import com.zwiedzak.ui.NearbyPlacesViewModel
import com.zwiedzak.ui.NearbyUiState
import com.zwiedzak.ui.PlaceActionsViewModel
import com.zwiedzak.ui.PlaceActionState
import com.zwiedzak.ui.auth.AuthState
import com.zwiedzak.ui.auth.AuthViewModel
import com.zwiedzak.ui.screens.AuthScreen
import com.zwiedzak.ui.screens.GroupsScreen
import com.zwiedzak.ui.screens.MapPlacesScreen
import com.zwiedzak.ui.screens.NearbyPlacesScreen
import com.zwiedzak.ui.screens.PlaceDetailScreen
import com.zwiedzak.ui.theme.ZwiedzakTheme
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {

    private val viewModel: NearbyPlacesViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()
    private val placeActionsViewModel: PlaceActionsViewModel by viewModels()
    private var invitation by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        invitation = if (savedInstanceState != null) savedInstanceState.getString("pending_invitation") else invitationFrom(intent)
        enableEdgeToEdge()
        RetrofitInstance.init(applicationContext)
        setContent {
            ZwiedzakTheme {
                ZwiedzakApp(
                    viewModel = viewModel,
                    authViewModel = authViewModel,
                    placeActionsViewModel = placeActionsViewModel,
                    initialRadiusKm = MapPreferences.getRadiusKm(applicationContext),
                    invitation = invitation,
                    onConsumeInvitation = { invitation = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        invitationFrom(intent)?.let { invitation = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pending_invitation", invitation)
        super.onSaveInstanceState(outState)
    }

    private fun invitationFrom(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        if (intent.action != Intent.ACTION_VIEW || uri.scheme != "zwiedzak" || uri.host != "invite") return null
        val token = uri.pathSegments.singleOrNull() ?: return null
        return uri.toString().takeIf { token.matches(Regex("[a-f0-9]{64}")) && uri.query == null && uri.fragment == null }
    }
}

@Composable
fun ZwiedzakApp(
    viewModel: NearbyPlacesViewModel,
    authViewModel: AuthViewModel,
    placeActionsViewModel: PlaceActionsViewModel,
    initialRadiusKm: Int,
    invitation: String? = null,
    onConsumeInvitation: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAuth by rememberSaveable { mutableStateOf(false) }
    var showGroups by rememberSaveable { mutableStateOf(false) }
    var groups by remember { mutableStateOf<List<TravelGroup>>(emptyList()) }
    var groupsReady by remember { mutableStateOf(false) }
    var groupsLoading by remember { mutableStateOf(false) }
    var groupsError by remember { mutableStateOf<String?>(null) }
    var groupsReload by remember { mutableIntStateOf(0) }
    var showMap by rememberSaveable { mutableStateOf(false) }
    var searchMapPlaces by remember { mutableStateOf<List<Place>?>(null) }
    var radiusKm by rememberSaveable {
        mutableIntStateOf(initialRadiusKm)
    }
    var mapCenterLatitude by rememberSaveable { mutableStateOf(52.23) }
    var mapCenterLongitude by rememberSaveable { mutableStateOf(21.01) }
    var hasSelectedMapCenter by rememberSaveable { mutableStateOf(false) }
    var mapUserLatitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var mapUserLongitude by rememberSaveable { mutableStateOf<Double?>(null) }
    val selectedPlace by viewModel.selectedPlace.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val mapUiState by viewModel.mapUiState.collectAsState()
    val authState by authViewModel.authState.collectAsState()
    val tokenManager = remember(context) { AuthTokenManager.getInstance(context) }
    val activeGroup by tokenManager.activeGroup.collectAsState()
    val actionState by placeActionsViewModel.state.collectAsState()
    val screenStateHolder = rememberSaveableStateHolder()
    val sessionExpired by tokenManager.sessionExpired.collectAsState()
    val groupAccessLost by tokenManager.groupAccessLost.collectAsState()

    LaunchedEffect(Unit) {
        authViewModel.checkAuthStatus(context)
    }
    LaunchedEffect(sessionExpired) {
        if (sessionExpired) authViewModel.onSessionExpired(context)
    }
    LaunchedEffect(groupAccessLost) {
        if (groupAccessLost) {
            showGroups = true
            groupsReload++
        }
    }
    LaunchedEffect(authState, groupsReload) {
        if (authState is AuthState.Authenticated) {
            groupsLoading = true
            groupsError = null
            try {
                val items = RetrofitInstance.api.getGroups().items
                groups = items
                if (items.none { it.id == tokenManager.activeGroupId() }) {
                    tokenManager.setActiveGroup(items.firstOrNull()?.id)
                }
                groupsReady = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                groupsReady = false
                groupsError = "Nie udało się pobrać grup: ${e.localizedMessage ?: "błąd połączenia"}"
            } finally {
                groupsLoading = false
            }
        } else if (authState is AuthState.Unauthenticated) {
            groups = emptyList()
            groupsReady = false
            groupsError = null
        }
    }
    LaunchedEffect(invitation, authState, actionState) {
        if (invitation != null && actionState !is PlaceActionState.Loading) {
            if (authState is AuthState.Authenticated) {
                showGroups = true
                showAuth = false
                viewModel.selectPlace(null)
                showMap = false
            } else if (authState is AuthState.Unauthenticated) {
                showAuth = true
            }
        }
    }
    LaunchedEffect(activeGroup) {
        viewModel.clearSessionPlaces()
        viewModel.selectPlace(null)
        searchMapPlaces = null
        showMap = false
        if (activeGroup != null && authState is AuthState.Authenticated) {
            viewModel.fetchLocationAndPlaces(context, radiusKm * 1000)
        }
    }
    LaunchedEffect(authState) {
        if (authState is AuthState.Unauthenticated) {
            if (selectedPlace != null) viewModel.selectPlace(null)
            searchMapPlaces = null
            if (showMap) {
                viewModel.clearSessionPlaces()
                viewModel.fetchMapPlaces(mapCenterLatitude, mapCenterLongitude, radiusKm * 1000)
            }
        }
    }

    if (sessionExpired) {
        AlertDialog(
            onDismissRequest = tokenManager::acknowledgeExpiration,
            title = { Text("Sesja zakończona") },
            text = { Text("Token wygasł lub jest nieprawidłowy. Zostałeś automatycznie wylogowany. Zaloguj się ponownie.") },
            confirmButton = {
                TextButton(onClick = tokenManager::acknowledgeExpiration) {
                    Icon(Icons.Default.Check, contentDescription = "OK")
                }
            }
        )
    }
    if (groupAccessLost) {
        AlertDialog(
            onDismissRequest = tokenManager::acknowledgeGroupAccessLost,
            title = { Text("Brak dostępu do grupy") },
            text = { Text("Nie jesteś już członkiem tej grupy. Sprawdź listę dostępnych grup.") },
            confirmButton = {
                TextButton(onClick = tokenManager::acknowledgeGroupAccessLost) {
                    Icon(Icons.Default.Check, contentDescription = "OK")
                }
            }
        )
    }

    LaunchedEffect(uiState) {
        val success = uiState as? NearbyUiState.Success
        if (!hasSelectedMapCenter && success != null) {
            mapCenterLatitude = success.userLat
            mapCenterLongitude = success.userLng
        }
    }
    LaunchedEffect(showMap, searchMapPlaces, mapCenterLatitude, mapCenterLongitude, radiusKm) {
        if (showMap && searchMapPlaces == null) {
            viewModel.fetchMapPlaces(
                mapCenterLatitude,
                mapCenterLongitude,
                radiusKm * 1000
            )
        }
    }

    val backFromPlaceDetails: () -> Unit = {
        viewModel.selectPlace(null)
        val current = uiState as? NearbyUiState.Success
        if (current != null) {
            viewModel.retryApiFetch(current.userLat, current.userLng, radiusKm * 1000)
        }
    }

    BackHandler(enabled = showAuth || (showGroups && activeGroup != null) || selectedPlace != null || showMap) {
        if (showAuth) {
            showAuth = false
        } else if (showGroups && activeGroup != null) {
            showGroups = false
        } else if (selectedPlace != null) {
            backFromPlaceDetails()
        } else if (showMap) {
            showMap = false
            searchMapPlaces = null
        }
    }

    when {
        showAuth -> AuthScreen(
            authViewModel = authViewModel,
            onBackClick = { showAuth = false }
        )
        authState is AuthState.Authenticated && (showGroups || !groupsReady || activeGroup == null) -> GroupsScreen(
            groups = groups,
            activeGroup = activeGroup.takeIf { groupsReady },
            loading = groupsLoading,
            loadError = groupsError,
            initialInvitation = invitation,
            onConsumeInvitation = onConsumeInvitation,
            onSelect = { tokenManager.setActiveGroup(it) },
            onReload = { groupsReload++ },
            onBack = { showGroups = false },
            onLogout = { authViewModel.logout(context); showGroups = false },
            onGroupCleared = {
                viewModel.clearSessionPlaces()
                viewModel.fetchLocationAndPlaces(context, radiusKm * 1000)
            }
        )
        selectedPlace != null -> PlaceDetailScreen(
            place = selectedPlace!!,
            placeActionsViewModel = placeActionsViewModel,
            isAuthenticated = authState is AuthState.Authenticated,
            onAuthClick = { showAuth = true },
            onBackClick = backFromPlaceDetails
        )
        showMap -> {
            val success = uiState as? NearbyUiState.Success
            val mapSuccess = mapUiState as? NearbyUiState.Success
            val mapError = mapUiState as? NearbyUiState.Error
            val displayedPlaces = if (mapError != null) null else mapSuccess ?: success
            MapPlacesScreen(
                places = searchMapPlaces ?: displayedPlaces?.places.orEmpty(),
                isMockData = displayedPlaces?.isMockData == true,
                apiErrorMessage = if (searchMapPlaces != null) null else mapError?.message ?: displayedPlaces?.apiErrorMessage,
                showSearchResults = searchMapPlaces != null,
                centerLatitude = mapCenterLatitude,
                centerLongitude = mapCenterLongitude,
                userLatitude = mapUserLatitude ?: success?.userLat,
                userLongitude = mapUserLongitude ?: success?.userLng,
                radiusKm = radiusKm,
                onRadiusChange = { newRadiusKm ->
                    radiusKm = newRadiusKm
                    MapPreferences.setRadiusKm(context, newRadiusKm)
                    viewModel.retryApiFetch(
                        success?.userLat ?: mapCenterLatitude,
                        success?.userLng ?: mapCenterLongitude,
                        newRadiusKm * 1000
                    )
                },
                onCenterChange = { latitude, longitude ->
                    hasSelectedMapCenter = true
                    mapCenterLatitude = latitude
                    mapCenterLongitude = longitude
                },
                onUserLocationChange = { latitude, longitude ->
                    mapUserLatitude = latitude
                    mapUserLongitude = longitude
                },
                onPlaceClick = viewModel::selectPlace,
                onBackClick = {
                    showMap = false
                    searchMapPlaces = null
                }
            )
        }
        else -> key(activeGroup) { screenStateHolder.SaveableStateProvider("nearby-${activeGroup ?: "public"}") {
            NearbyPlacesScreen(
                viewModel = viewModel,
                authViewModel = authViewModel,
                placeActionsViewModel = placeActionsViewModel,
                radiusKm = radiusKm,
                onRadiusChange = { newRadiusKm ->
                    radiusKm = newRadiusKm
                    MapPreferences.setRadiusKm(context, newRadiusKm)
                },
                onPlaceClick = viewModel::selectPlace,
                onAuthClick = { showAuth = true },
                onGroupsClick = { showGroups = true },
                onMapClick = {
                    searchMapPlaces = null
                    showMap = true
                },
                onShowSearchResultsMap = { places ->
                    searchMapPlaces = places
                    showMap = true
                }
            )
        } }
    }
}
