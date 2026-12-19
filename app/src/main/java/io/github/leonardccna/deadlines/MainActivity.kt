package io.github.leonardccna.deadlines

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.leonardccna.deadlines.reminders.Notifications
import io.github.leonardccna.deadlines.ui.DeadlinesTheme
import io.github.leonardccna.deadlines.ui.EditScreen
import io.github.leonardccna.deadlines.ui.EditViewModel
import io.github.leonardccna.deadlines.ui.HomeScreen
import io.github.leonardccna.deadlines.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DeadlinesApp).container
        setContent {
            DeadlinesTheme { DeadlinesNav(container) }
        }
    }
}

private const val DELETED = "deleted"

@Composable
fun DeadlinesNav(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") { entry ->
            val vm: HomeViewModel = viewModel(
                factory = viewModelFactory { initializer { HomeViewModel(container.repository, container.clock, container.zone) } },
            )
            val state by vm.state.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val snackbar = remember { SnackbarHostState() }
            var remindersOff by remember { mutableStateOf(Notifications.needsPermission(context)) }
            LifecycleResumeEffect(Unit) {
                remindersOff = Notifications.needsPermission(context)
                onPauseOrDispose {}
            }
            val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                remindersOff = !granted
            }

            // The edit screen asks for a delete by handing back the id; deleting here lets the snackbar offer Undo.
            // Collected as a stream of one-off events: keying an effect on the id would cancel it when it's reset.
            LaunchedEffect(entry) {
                entry.savedStateHandle.getStateFlow(DELETED, 0L).collect { id ->
                    if (id == 0L) return@collect
                    entry.savedStateHandle[DELETED] = 0L
                    val removed = vm.delete(id) ?: return@collect
                    // Room may resume on its own thread; the snackbar belongs on the main one.
                    launch(Dispatchers.Main) {
                        val result = snackbar.showSnackbar("Deleted \"${removed.title}\"", actionLabel = "Undo", duration = SnackbarDuration.Long)
                        if (result == SnackbarResult.ActionPerformed) vm.restore(removed)
                    }
                }
            }

            HomeScreen(
                state = state,
                remindersOff = remindersOff,
                onAdd = { nav.navigate("edit/0") },
                onOpen = { id -> nav.navigate("edit/$id") },
                onToggleDone = vm::setDone,
                onTurnOnReminders = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                snackbarHost = snackbar,
            )
        }
        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            val vm: EditViewModel = viewModel(
                factory = viewModelFactory { initializer { EditViewModel(container.repository, container.clock, container.zone, id) } },
            )
            val form by vm.form.collectAsStateWithLifecycle()
            val units by vm.units.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            EditScreen(
                form = form,
                units = units,
                onEdit = vm::edit,
                onSave = {
                    scope.launch {
                        val saved = vm.save()
                        // Navigation must happen on the main thread, wherever the database call resumed.
                        withContext(Dispatchers.Main) { if (saved) nav.popBackStack() }
                    }
                },
                onBack = { nav.popBackStack() },
                onDelete = {
                    nav.previousBackStackEntry?.savedStateHandle?.set(DELETED, id)
                    nav.popBackStack()
                },
                onAddUnit = vm::addUnit,
            )
        }
    }
}
