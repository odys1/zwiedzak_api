package com.zwiedzak.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zwiedzak.data.model.CategoryNameRequest
import com.zwiedzak.data.model.PlaceCategory
import com.zwiedzak.data.network.RetrofitInstance
import com.zwiedzak.ui.CategoriesState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

@Composable
fun CategoryManagementDialog(
    categoriesState: CategoriesState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<PlaceCategory?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<PlaceCategory?>(null) }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { onRefresh() }

    fun submit(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                operation()
                editing = null
                adding = false
                deleting = null
                onRefresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                error = when (e.code()) {
                    403 -> "Brak uprawnień administratora."
                    404 -> "Kategoria już nie istnieje."
                    409 -> "Nie można usunąć kategorii przypisanej do obiektu."
                    else -> "Nie udało się zapisać zmiany (${e.code()})."
                }
                onRefresh()
            } catch (e: IOException) {
                error = "Brak połączenia. Zmiana mogła zostać zapisana; sprawdź listę przed ponowieniem."
                onRefresh()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Kategorie obiektów") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Zmiany dotyczą wszystkich grup.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                when (categoriesState) {
                    is CategoriesState.Success -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(categoriesState.items, key = { it.code }) { category ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(category.name, modifier = Modifier.weight(1f))
                                TextButton(enabled = !busy, onClick = {
                                    editing = category
                                    name = category.name
                                    error = null
                                }) { Text("Zmień") }
                                TextButton(enabled = !busy, onClick = {
                                    deleting = category
                                    error = null
                                }) { Text("Usuń") }
                            }
                        }
                    }
                    is CategoriesState.Error -> {
                        Text(categoriesState.message, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRefresh) { Text("Ponów") }
                    }
                    else -> Text("Pobieranie kategorii…")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { adding = true; name = ""; error = null }) {
                Text("Dodaj")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Zamknij") } }
    )

    if (adding || editing != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) { adding = false; editing = null } },
            title = { Text(if (adding) "Nowa kategoria" else "Zmień nazwę kategorii") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nazwa") })
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && name.trim().isNotEmpty(), onClick = {
                    val category = editing
                    val request = CategoryNameRequest(name.trim())
                    submit {
                        if (category == null) RetrofitInstance.nonRetryingApi.createCategory(request)
                        else RetrofitInstance.nonRetryingApi.renameCategory(category.code, request)
                    }
                }) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { adding = false; editing = null }) { Text("Anuluj") }
            }
        )
    }
    deleting?.let { category ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleting = null },
            title = { Text("Usuń kategorię") },
            text = {
                Column {
                    Text("Usunąć kategorię „${category.name}”? Nie można usunąć kategorii przypisanej do obiektu.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    submit {
                        val response = RetrofitInstance.nonRetryingApi.deleteCategory(category.code)
                        if (!response.isSuccessful) throw HttpException(response)
                    }
                }) { Text("Usuń") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { deleting = null }) { Text("Anuluj") } }
        )
    }
}
