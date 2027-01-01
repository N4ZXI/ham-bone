package app.hambone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hambone.ui.ExamScreen
import app.hambone.ui.HamBoneTheme
import app.hambone.ui.HistoryScreen
import app.hambone.ui.HomeScreen
import app.hambone.ui.PoolsScreen
import app.hambone.ui.PracticeScreen
import app.hambone.ui.ResultScreen
import app.hambone.ui.SessionsScreen
import app.hambone.ui.SetupScreen
import app.hambone.ui.WelcomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HamBoneTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HamBoneApp()
                }
            }
        }
    }
}

@Composable
fun HamBoneApp(vm: AppViewModel = viewModel()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (vm.route) {
            Route.WELCOME -> WelcomeScreen(vm)
            Route.SETUP -> SetupScreen(vm)
            Route.HOME -> HomeScreen(vm)
            Route.POOLS -> PoolsScreen(vm)
            Route.PRACTICE -> PracticeScreen(vm)
            Route.EXAM -> ExamScreen(vm)
            Route.RESULT -> ResultScreen(vm)
            Route.HISTORY -> HistoryScreen(vm)
            Route.SESSIONS -> SessionsScreen(vm)
        }
    }
}
