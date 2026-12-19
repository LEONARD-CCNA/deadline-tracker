package io.github.leonardccna.deadlines.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.leonardccna.deadlines.R
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Kind
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    form: EditForm,
    units: List<CourseUnit>,
    onEdit: ((EditForm) -> EditForm) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onAddUnit: suspend (code: String, name: String) -> String?,
) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var addingUnit by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (form.isNew) "New deadline" else "Edit deadline", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
                },
                actions = {
                    if (!form.isNew) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete")) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = "Delete")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = form.title,
                onValueChange = { value -> onEdit { it.copy(title = value) } },
                label = { Text("What's due") },
                placeholder = { Text("CAT 2, Lab report 3…") },
                isError = Field.TITLE in form.errors,
                supportingText = titleError(form),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().testTag("title"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Unit", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
                    items(units, key = { it.id }) { unit ->
                        FilterChip(
                            selected = form.unitId == unit.id,
                            onClick = { onEdit { it.copy(unitId = if (it.unitId == unit.id) null else unit.id) } },
                            label = { Text(unit.code) },
                            leadingIcon = { Surface(Modifier.size(10.dp), shape = CircleShape, color = unitColour(unit.colour)) {} },
                        )
                    }
                    item(key = "new-unit") {
                        FilterChip(
                            selected = false,
                            onClick = { addingUnit = true },
                            label = { Text("New unit") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("new-unit"),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Kind", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Kind.entries) { kind ->
                        FilterChip(
                            selected = form.kind == kind,
                            onClick = { onEdit { it.copy(kind = kind) } },
                            label = { Text(kind.label) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Due", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.weight(1f).testTag("date")) {
                        Text(form.date?.format(DATE) ?: "Pick a day")
                    }
                    OutlinedButton(onClick = { pickingTime = true }, modifier = Modifier.testTag("time")) {
                        Text(form.time.format(TIME))
                    }
                }
                form.errors[Field.DATE]?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedTextField(
                value = form.weight,
                onValueChange = { value -> onEdit { it.copy(weight = value.filter(Char::isDigit).take(3)) } },
                label = { Text("Weight (optional)") },
                suffix = { Text("% of the unit") },
                isError = Field.WEIGHT in form.errors,
                supportingText = { Text(form.errors[Field.WEIGHT] ?: "How much of your final mark it's worth.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("weight"),
            )

            OutlinedTextField(
                value = form.notes,
                onValueChange = { value -> onEdit { it.copy(notes = value) } },
                label = { Text("Notes (optional)") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!form.isNew) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Done", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = form.done, onCheckedChange = { value -> onEdit { it.copy(done = value) } })
                }
            }

            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save")) {
                Text(if (form.isNew) "Add deadline" else "Save changes")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (form.date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onEdit { it.copy(date = date) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingTime) {
        val state = rememberTimePickerState(initialHour = form.time.hour, initialMinute = form.time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Due at") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    onEdit { it.copy(time = LocalTime.of(state.hour, state.minute)) }
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
        )
    }

    if (addingUnit) {
        NewUnitDialog(onDismiss = { addingUnit = false }, onAdd = onAddUnit)
    }
}

@Composable
private fun NewUnitDialog(onDismiss: () -> Unit, onAdd: suspend (String, String) -> String?) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New unit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; error = null },
                    label = { Text("Unit code") },
                    placeholder = { Text("BSD 3204") },
                    isError = error != null,
                    supportingText = message(error),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.testTag("unit-code"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    placeholder = { Text("Software Testing") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    error = onAdd(code, name)
                    if (error == null) onDismiss()
                }
            }, modifier = Modifier.testTag("add-unit")) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** An error under a field, or nothing. */
private fun message(text: String?): (@Composable () -> Unit)? = if (text == null) null else { { Text(text) } }

private fun titleError(form: EditForm): (@Composable () -> Unit)? = message(form.errors[Field.TITLE])
