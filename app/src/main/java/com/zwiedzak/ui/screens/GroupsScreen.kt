package com.zwiedzak.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zwiedzak.data.model.*
import com.zwiedzak.data.network.RetrofitInstance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

internal fun invitationToken(value: String): String? {
    val input = value.trim()
    val token = if (input.startsWith("zwiedzak://invite/")) input.removePrefix("zwiedzak://invite/") else input
    return token.takeIf { it.matches(Regex("[a-f0-9]{64}")) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(
    groups: List<TravelGroup>,
    activeGroup: String?,
    loading: Boolean,
    loadError: String?,
    initialInvitation: String?,
    onConsumeInvitation: () -> Unit,
    onSelect: (String) -> Unit,
    onReload: () -> Unit,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onGroupCleared: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var groupName by rememberSaveable { mutableStateOf("") }
    var inviteInput by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<InvitationPreview?>(null) }
    var inviteToken by remember { mutableStateOf<String?>(null) }
    var membersFor by remember { mutableStateOf<TravelGroup?>(null) }
    var deleteGroup by remember { mutableStateOf<TravelGroup?>(null) }
    var deletionContents by remember { mutableStateOf<GroupContents?>(null) }
    var clearGroup by remember { mutableStateOf<TravelGroup?>(null) }
    var members by remember { mutableStateOf<List<GroupMember>>(emptyList()) }
    var removeMember by remember { mutableStateOf<GroupMember?>(null) }
    var messageMember by remember { mutableStateOf<GroupMember?>(null) }
    var messageText by remember { mutableStateOf("") }
    val runAction: (suspend () -> Unit) -> Unit = { action ->
        if (!busy) {
            scope.launch {
                busy = true
                error = null
                message = null
                try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    error = if (e.code() >= 500) {
                        "Błąd serwera (HTTP ${e.code()}). Sprawdź wynik przed ponowieniem."
                    } else {
                        "Operacja nie powiodła się (HTTP ${e.code()})."
                    }
                } catch (e: IOException) {
                    error = "Brak odpowiedzi serwera. Operacja mogła się powieść; sprawdź wynik przed ponowieniem."
                } catch (e: Exception) {
                    error = e.localizedMessage ?: "Nie udało się wykonać operacji."
                } finally {
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(initialInvitation) {
        if (initialInvitation != null) {
            inviteInput = initialInvitation
            preview = null
            inviteToken = null
            onConsumeInvitation()
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Grupy") }, actions = {
            if (activeGroup != null) TextButton(onClick = onBack) {
                Icon(Icons.Default.Check, contentDescription = "Gotowe")
            }
        })
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            loadError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onReload) {
                    Icon(Icons.Default.Refresh, contentDescription = "Ponów pobieranie grup")
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            message?.let { Text(it) }
            if (!loading && groups.isEmpty()) {
                Text("Utwórz grupę albo przyjmij zaproszenie, aby korzystać z konta.")
            }
            groups.forEach { group ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(group.name, style = MaterialTheme.typography.titleMedium)
                            if (group.id == activeGroup) Text("Aktywna")
                        }
                        Row {
                            if (group.id != activeGroup) {
                                TextButton(enabled = !busy, onClick = { onSelect(group.id) }) {
                                    Icon(Icons.Default.Check, contentDescription = "Wybierz grupę")
                                }
                            }
                            if (group.isOwner) {
                                TextButton(enabled = !busy, onClick = {
                                    runAction {
                                        members = RetrofitInstance.api.getGroupMembers(group.id).items
                                        membersFor = group
                                    }
                                }) { Icon(Icons.Default.Group, contentDescription = "Członkowie") }
                                TextButton(enabled = !busy, onClick = {
                                    runAction {
                                        val invitation = RetrofitInstance.nonRetryingApi.createGroupInvitation(group.id)
                                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                            .putExtra(Intent.EXTRA_TEXT, invitation.link)
                                        try {
                                            context.startActivity(Intent.createChooser(send, "Wyślij zaproszenie"))
                                        } catch (e: ActivityNotFoundException) {
                                            error = "Nie znaleziono aplikacji do udostępnienia zaproszenia."
                                        }
                                        message = "Zaproszenie jest jednorazowe i ważne przez 7 dni."
                                    }
                                }) { Icon(Icons.Default.GroupAdd, contentDescription = "Zaproś do grupy") }
                                TextButton(enabled = !busy, onClick = { clearGroup = group }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Wyczyść grupę")
                                }
                                TextButton(enabled = !busy, onClick = {
                                    runAction {
                                        deletionContents = RetrofitInstance.api.getGroupContents(group.id)
                                        deleteGroup = group
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Usuń grupę")
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Text("Nowa grupa", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = groupName, onValueChange = { groupName = it }, label = { Text("Nazwa grupy") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Button(enabled = !busy && groupName.isNotBlank(), onClick = {
                runAction {
                    val group = try {
                        RetrofitInstance.nonRetryingApi.createGroup(CreateGroupRequest(groupName.trim()))
                    } catch (e: HttpException) {
                        if (e.code() == 409) throw IllegalStateException("Nazwa grupy jest już zajęta.", e)
                        throw e
                    }
                    groupName = ""
                    onSelect(group.id)
                    onReload()
                }
            }) { Icon(Icons.Default.Add, contentDescription = "Utwórz grupę") }
            HorizontalDivider()
            Text("Zaproszenie", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = inviteInput,
                onValueChange = { inviteInput = it; preview = null; inviteToken = null },
                label = { Text("Link lub kod zaproszenia") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(enabled = !busy && inviteInput.isNotBlank(), onClick = {
                val token = invitationToken(inviteInput)
                if (token == null) {
                    error = "Nieprawidłowy link zaproszenia."
                } else {
                    runAction {
                        preview = RetrofitInstance.api.previewGroupInvitation(InvitationRequest(token))
                        inviteToken = token
                    }
                }
            }) { Icon(Icons.Default.Search, contentDescription = "Sprawdź zaproszenie") }
            if (activeGroup == null) {
                TextButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Wyloguj się")
                }
            }
        }
    }

    preview?.let { invitation ->
        AlertDialog(
            onDismissRequest = { if (!busy) preview = null },
            title = { Text("Dołącz do grupy") },
            text = {
                Column {
                    Text("Czy chcesz dołączyć do grupy „${invitation.name}”? Twoje wizyty pozostaną prywatne.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    val token = inviteToken ?: return@TextButton
                    runAction {
                        val result = RetrofitInstance.nonRetryingApi.acceptGroupInvitation(InvitationRequest(token))
                        preview = null
                        inviteToken = null
                        inviteInput = ""
                        onSelect(result.groupId)
                        onReload()
                    }
                }) { Icon(Icons.Default.Check, contentDescription = "Dołącz do grupy") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { preview = null }) {
                Icon(Icons.Default.Close, contentDescription = "Anuluj")
            } }
        )
    }
    membersFor?.let { group ->
        AlertDialog(
            onDismissRequest = { if (!busy) membersFor = null },
            title = { Text("Członkowie: ${group.name}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    members.forEach { member ->
                        Text(member.email + if (member.isOwner) " (właściciel)" else "")
                        if (group.isOwner && !member.isOwner) {
                            Row {
                                TextButton(enabled = !busy, onClick = { messageMember = member; messageText = "" }) {
                                    Icon(Icons.Default.Email, contentDescription = "Wyślij wiadomość")
                                }
                                TextButton(enabled = !busy, onClick = { removeMember = member }) {
                                    Icon(Icons.Default.PersonRemove, contentDescription = "Usuń członka")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { membersFor = null }) {
                Icon(Icons.Default.Close, contentDescription = "Zamknij")
            } }
        )
    }
    deleteGroup?.let { group ->
        val contents = deletionContents
        if (contents != null) {
            GroupDeletionDialog(
                group = group,
                contents = contents,
                busy = busy,
                error = error,
                onDismiss = { deleteGroup = null; deletionContents = null },
                onConfirm = {
                    runAction {
                        val response = RetrofitInstance.nonRetryingApi.deleteGroup(group.id, contents.hasData)
                        if (!response.isSuccessful) {
                            if (response.code() == 409) {
                                deleteGroup = null
                                deletionContents = null
                                throw IllegalStateException("Zawartość grupy się zmieniła. Sprawdź ją ponownie.")
                            }
                            throw HttpException(response)
                        }
                        deleteGroup = null
                        deletionContents = null
                        membersFor = null
                        onReload()
                    }
                }
            )
        }
    }
    clearGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { if (!busy) clearGroup = null },
            title = { Text("Wyczyść grupę") },
            text = {
                Column {
                    Text("Wyczyścić grupę „${group.name}”? Usunięci zostaną inni członkowie, zaproszenia, zdjęcia innych osób oraz miejsca spoza Twojej listy. Twoje miejsca, ich opisy i Twoje zdjęcia pozostaną w grupie. Konta i wizyty nie zostaną usunięte.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    runAction {
                        RetrofitInstance.nonRetryingApi.clearGroup(group.id)
                        clearGroup = null
                        membersFor = null
                        if (group.id == activeGroup) onGroupCleared()
                        onReload()
                    }
                }) {
                    Icon(Icons.Default.Check, contentDescription = "Potwierdź wyczyszczenie grupy")
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { clearGroup = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Anuluj")
                }

            }
        )
    }
    removeMember?.let { member ->
        AlertDialog(
            onDismissRequest = { removeMember = null },
            title = { Text("Usuń członka") },
            text = {
                Column {
                    Text("Usunąć ${member.email} z grupy? Utraci dostęp do jej opisów i zdjęć.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    val group = membersFor ?: return@TextButton
                    runAction {
                        RetrofitInstance.nonRetryingApi.removeGroupMember(group.id, member.id)
                        members = RetrofitInstance.api.getGroupMembers(group.id).items
                        removeMember = null
                    }
                }) { Icon(Icons.Default.PersonRemove, contentDescription = "Usuń członka") }
            },
            dismissButton = { TextButton(onClick = { removeMember = null }) {
                Icon(Icons.Default.Close, contentDescription = "Anuluj")
            } }
        )
    }
    messageMember?.let { member ->
        AlertDialog(
            onDismissRequest = { if (!busy) messageMember = null },
            title = { Text("Wiadomość do ${member.email}") },
            text = {
                Column {
                    OutlinedTextField(value = messageText, onValueChange = { messageText = it },
                        label = { Text("Wiadomość (maks. 1000 znaków)") })
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && messageText.isNotBlank() && messageText.length <= 1000, onClick = {
                    val group = membersFor ?: return@TextButton
                    runAction {
                        RetrofitInstance.nonRetryingApi.sendGroupMessage(group.id, member.id, GroupMessageRequest(messageText))
                        messageMember = null
                        membersFor = null
                        message = "Wiadomość wysłana na adres e-mail."
                    }
                }) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Wyślij wiadomość") }
            },
            dismissButton = { TextButton(onClick = { messageMember = null }) {
                Icon(Icons.Default.Close, contentDescription = "Anuluj")
            } }
        )
    }
}

@Composable
internal fun GroupDeletionDialog(
    group: TravelGroup,
    contents: GroupContents,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var finalConfirmation by remember(group.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (finalConfirmation) "Ostateczne potwierdzenie" else "Usuwanie grupy") },
        text = {
            Column {
                if (contents.hasData) {
                    Text("Grupa „${group.name}” zawiera: miejsc ${contents.places}, zdjęć ${contents.images}, innych członków ${contents.members}, aktywnych zaproszeń ${contents.invitations}.")
                } else {
                    Text("Grupa „${group.name}” nie zawiera miejsc, zdjęć, innych członków ani aktywnych zaproszeń.")
                }
                Text("Usunięcie jest nieodwracalne. Konta, publiczne miejsca i prywatne wizyty pozostaną.")
                if (finalConfirmation) Text("Czy na pewno trwale usunąć grupę i jej dane?")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (contents.hasData && !finalConfirmation) finalConfirmation = true else onConfirm()
            }) {
                Text(if (contents.hasData && !finalConfirmation) "Dalej" else "Usuń grupę")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Anuluj") }
        }
    )
}
