package io.github.leonardccna.deadlines.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leonardccna.deadlines.R
import io.github.leonardccna.deadlines.model.Crunch
import io.github.leonardccna.deadlines.model.DayLoad
import io.github.leonardccna.deadlines.model.Group
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    remindersOff: Boolean,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onToggleDone: (Long, Boolean) -> Unit,
    onTurnOnReminders: () -> Unit,
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Deadlines", fontWeight = FontWeight.SemiBold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text("Add deadline") },
                modifier = Modifier.testTag("add"),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        if (state.empty) {
            EmptyState(Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (remindersOff) item(key = "reminders") { RemindersOff(onTurnOnReminders) }
            state.nextUp?.let { next -> item(key = "next") { NextUp(next, onOpen) } }
            if (state.workload.any { it.count > 0 }) {
                item(key = "workload") { Workload(state.workload, state.crunches) }
            }
            for (section in state.sections) {
                item(key = "header-${section.group}") { SectionHeader(section) }
                items(section.items, key = { it.id }) { item -> DeadlineRow(item, onOpen, onToggleDone) }
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text("Nothing due yet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Add your CATs, assignments and exams. You'll see what's due first, how busy each week is, and get a reminder a day before and three hours before each one.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RemindersOff(onTurnOn: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Reminders are off, so you won't be told when something's due.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onTurnOn) { Text("Turn on") }
        }
    }
}

@Composable
private fun NextUp(item: DeadlineItem, onOpen: (Long) -> Unit) {
    val urgent = item.group == Group.TODAY
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen(item.id) }.testTag("next-up"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Next up", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(6.dp))
            Text(
                item.countdown.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (urgent) todayColour() else MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(item.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(item.unitName ?: item.unitCode, item.kind, item.due).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

/** The next two weeks as a row of bars, one per day, so a busy week shows before it arrives. */
@Composable
private fun Workload(days: List<DayLoad>, crunches: List<Crunch>) {
    val most = days.maxOf { it.count }.coerceAtLeast(1)
    val inCrunch = { day: DayLoad -> crunches.any { !day.date.isBefore(it.start) && !day.date.isAfter(it.end) } }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("The next two weeks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(64.dp).semantics {
                    contentDescription = days.filter { it.count > 0 }.joinToString("; ", prefix = "Deadlines in the next two weeks: ") {
                        "${it.date.format(SHORT_DAY)}, ${it.count}"
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (day in days) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        val fraction = if (day.count == 0) 0.06f else day.count.toFloat() / most
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction)
                                .background(
                                    when {
                                        day.count == 0 -> MaterialTheme.colorScheme.outlineVariant
                                        inCrunch(day) -> lateColour()
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEachIndexed { index, day ->
                    Text(
                        day.date.dayOfWeek.name.take(1),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
            Text(
                "From today, ${days.first().date.format(SHORT_DAY)}, to ${days.last().date.format(SHORT_DAY)}",
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            for (crunch in crunches) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Busy stretch: ${crunch.count} deadlines from ${crunch.start.format(SHORT_DAY)} to ${crunch.end.format(SHORT_DAY)}. Start early.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = lateColour(),
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(section: Section) {
    val colour = when (section.group) {
        Group.OVERDUE -> lateColour()
        Group.TODAY -> todayColour()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        "${section.group.title} (${section.items.size})",
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = colour,
    )
}

@Composable
private fun DeadlineRow(item: DeadlineItem, onOpen: (Long) -> Unit, onToggleDone: (Long, Boolean) -> Unit) {
    val countdownColour = when {
        item.done -> MaterialTheme.colorScheme.onSurfaceVariant
        item.group == Group.OVERDUE -> lateColour()
        item.group == Group.TODAY -> todayColour()
        else -> MaterialTheme.colorScheme.onSurface
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen(item.id) }.testTag("deadline-${item.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.height(IntrinsicSize.Min).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(unitColour(item.colour)))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(item.unitCode, item.kind, item.weight?.let { "$it%" }).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(item.due, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!item.done) {
                Text(
                    item.countdown,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = countdownColour,
                )
            }
            Checkbox(
                checked = item.done,
                onCheckedChange = { onToggleDone(item.id, it) },
                modifier = Modifier.testTag("done-${item.id}").semantics {
                    contentDescription = "Done: ${item.title}"
                    stateDescription = if (item.done) "Done" else "Not done"
                },
            )
        }
    }
}
