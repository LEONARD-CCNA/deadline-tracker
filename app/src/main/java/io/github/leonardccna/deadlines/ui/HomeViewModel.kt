package io.github.leonardccna.deadlines.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leonardccna.deadlines.data.Repository
import io.github.leonardccna.deadlines.model.CourseUnit
import io.github.leonardccna.deadlines.model.Crunch
import io.github.leonardccna.deadlines.model.DayLoad
import io.github.leonardccna.deadlines.model.Deadline
import io.github.leonardccna.deadlines.model.Group
import io.github.leonardccna.deadlines.model.countdown
import io.github.leonardccna.deadlines.model.crunches
import io.github.leonardccna.deadlines.model.dueLabel
import io.github.leonardccna.deadlines.model.groupOf
import io.github.leonardccna.deadlines.model.workload
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** One row in the list, already worded for the screen. */
data class DeadlineItem(
    val id: Long,
    val title: String,
    val unitCode: String?,
    val unitName: String?,
    val colour: Int?,
    val kind: String,
    val due: String,
    val countdown: String,
    val weight: Int?,
    val done: Boolean,
    val group: Group,
)

data class Section(val group: Group, val items: List<DeadlineItem>)

data class HomeState(
    val loading: Boolean = true,
    val sections: List<Section> = emptyList(),
    val nextUp: DeadlineItem? = null,
    val workload: List<DayLoad> = emptyList(),
    val crunches: List<Crunch> = emptyList(),
) {
    val empty: Boolean get() = !loading && sections.isEmpty()
}

/** Builds the whole home screen from the data and the time. A plain function, so it is tested without Android. */
fun homeState(deadlines: List<Deadline>, units: List<CourseUnit>, now: Instant, zone: ZoneId): HomeState {
    val byId = units.associateBy { it.id }
    val items = deadlines.map { d ->
        val unit = d.unitId?.let(byId::get)
        DeadlineItem(
            id = d.id,
            title = d.title,
            unitCode = unit?.code,
            unitName = unit?.name,
            colour = unit?.colour,
            kind = d.kind.label,
            due = dueLabel(d.due, now, zone),
            countdown = countdown(d.due, now),
            weight = d.weight,
            done = d.done,
            group = groupOf(d, now, zone),
        )
    }
    val due = deadlines.associate { it.id to it.due }
    val sections = Group.entries.mapNotNull { group ->
        val inGroup = items.filter { it.group == group }
        // Soonest first, except finished work, where the most recent comes first.
        val sorted = if (group == Group.DONE) inGroup.sortedByDescending { due[it.id] } else inGroup.sortedBy { due[it.id] }
        if (sorted.isEmpty()) null else Section(group, sorted)
    }
    val nextUp = items.filter { it.group != Group.DONE && it.group != Group.OVERDUE }.minByOrNull { due[it.id]!! }
    return HomeState(
        loading = false,
        sections = sections,
        nextUp = nextUp,
        workload = workload(deadlines, now, zone),
        crunches = crunches(deadlines, now, zone),
    )
}

/** Emits once a minute, so countdowns and groups move on while the screen is open. */
fun minuteTicks(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(60_000)
    }
}

class HomeViewModel(
    private val repository: Repository,
    private val clock: Clock,
    private val zone: ZoneId,
    ticks: Flow<Unit> = minuteTicks(),
) : ViewModel() {

    val state: StateFlow<HomeState> =
        combine(repository.deadlines, repository.units, ticks) { deadlines, units, _ -> homeState(deadlines, units, clock.instant(), zone) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { repository.get(id)?.let { repository.setDone(it, done) } }
    }

    /** Deletes and hands back the deadline, so the screen can offer Undo. */
    suspend fun delete(id: Long): Deadline? = repository.get(id)?.let { repository.delete(it) }

    fun restore(deadline: Deadline) {
        viewModelScope.launch { repository.restore(deadline) }
    }
}
