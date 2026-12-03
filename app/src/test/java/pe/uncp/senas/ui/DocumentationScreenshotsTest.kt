package pe.uncp.senas.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pe.uncp.senas.LspApplication
import pe.uncp.senas.data.local.ActivityDayDao
import pe.uncp.senas.data.local.ActivityDayEntity
import pe.uncp.senas.data.local.HistoryDao
import pe.uncp.senas.data.local.LetterMasteryEntity
import pe.uncp.senas.data.local.PracticeSessionEntity
import pe.uncp.senas.data.local.TranslationHistoryEntity
import pe.uncp.senas.data.local.UserDao
import pe.uncp.senas.data.local.UserEntity
import pe.uncp.senas.data.preferences.AppSettings
import pe.uncp.senas.data.preferences.PreferencesRepository
import pe.uncp.senas.data.preferences.ThemeMode
import pe.uncp.senas.data.repository.AuthRepository
import pe.uncp.senas.data.repository.HistoryRepository
import pe.uncp.senas.domain.MasteryCalculator
import pe.uncp.senas.domain.MasteryStatus
import pe.uncp.senas.domain.PracticeCurriculum
import pe.uncp.senas.domain.ProgressSummary
import pe.uncp.senas.domain.StreakCalculator
import pe.uncp.senas.ui.theme.SenasTheme
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Renders the real app screens with demo data at 360x800 dp and stores them as PNG
 * files in docs/informe/capturas for the course report annex.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class DocumentationScreenshotsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<LspApplication>()
    private val today = LocalDate.now().toEpochDay()

    private fun capture(name: String) {
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        val outDir = File(System.getProperty("user.dir"), "../docs/informe/capturas").canonicalFile
        outDir.mkdirs()
        val outFile = File(outDir, name)
        composeRule.runOnIdle {
            val view = composeRule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        assertTrue("$name must be written", outFile.exists() && outFile.length() > 5_000L)
    }

    private fun show(theme: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
        composeRule.setContent { SenasTheme(themeMode = theme) { content() } }
    }

    private val history = listOf(
        TranslationHistoryEntity(1, 1, "HOLA COMO ESTAS", "CAMERA", isFavorite = true, createdAtMs = System.currentTimeMillis() - 600_000),
        TranslationHistoryEntity(2, 1, "GRACIAS", "QUICK_PHRASE", createdAtMs = System.currentTimeMillis() - 3_600_000),
        TranslationHistoryEntity(3, 1, "HUANCAYO", "TEXT_TO_SIGN", isFavorite = true, createdAtMs = System.currentTimeMillis() - 86_400_000),
        TranslationHistoryEntity(4, 1, "BUENOS DIAS", "CAMERA", createdAtMs = System.currentTimeMillis() - 2 * 86_400_000),
    )

    private val historyRepo = HistoryRepository(FakeHistoryDao(history), FakeActivityDao())
    private val prefs get() = PreferencesRepository(app)
    private val authRepo get() = AuthRepository(FakeUserDao(), prefs, historyRepo)

    private val mastery = listOf("A", "E", "I", "O", "U", "B", "C", "L", "M", "N", "S", "Y").mapIndexed { i, letter ->
        val attempts = 4 + i % 3
        LetterMasteryEntity(1, letter, attempts = attempts, corrects = if (i < 8) attempts - (i % 2) else 1 + i % 2, totalConfidence = attempts * 0.8f)
    }

    private val grid = MasteryCalculator.buildLetterGrid(mastery)

    private val progress = ProgressSummary(
        masteredCount = grid.count { it.status == MasteryStatus.MASTERED },
        inProgressCount = grid.count { it.status == MasteryStatus.IN_PROGRESS },
        notStartedCount = grid.count { it.status == MasteryStatus.NOT_STARTED },
        totalRecognizable = PracticeCurriculum.recognizedLetters.size,
        averageAccuracy = MasteryCalculator.averageAccuracy(mastery),
        totalSessions = 9,
        bestTimedScore = 540,
        letterGrid = grid,
        streak = StreakCalculator.compute(
            mapOf(today to 3, today - 1 to 5, today - 2 to 2, today - 3 to 4, today - 5 to 1, today - 6 to 6),
            today,
        ),
    )

    private val sessions = listOf(
        PracticeSessionEntity(1, 1, "TIMED_CHALLENGE", null, "Reto contrarreloj", 540, 9, 11, 0.82f, 54, 60),
        PracticeSessionEntity(2, 1, "LESSON", "vowels", "Vocales", 250, 5, 5, 1f, 25, 48),
        PracticeSessionEntity(3, 1, "LESSON", "group1", "Consonantes I", 180, 4, 5, 0.8f, 20, 71),
    )

    private val user = UserEntity(id = 1, dni = "71234567", fullName = "María Quispe", passwordHash = "h", passwordSalt = "s", totalXp = 640)

    @Test
    fun onboarding() {
        show { OnboardingScreen(onFinish = {}) }
        capture("01-onboarding.png")
    }

    @Test
    fun login() {
        show { LoginScreen(authRepository = authRepo, onGoToRegister = {}, onAuthenticated = {}) }
        capture("02-login.png")
    }

    @Test
    fun register() {
        show { RegisterScreen(authRepository = authRepo, onGoToLogin = {}, onRegistered = {}) }
        capture("03-registro.png")
    }

    @Test
    fun translate() {
        // MediaPipe's native library is not available on the JVM: the model loader reports an error
        // in the background and the screen is rendered with the provided state instead.
        val vm = pe.uncp.senas.TranslatorViewModel(app)
        "HOLA PERU".forEach { vm.appendToPhrase(it.toString()) }
        val state = pe.uncp.senas.TranslationState(
            ready = true,
            guess = pe.uncp.senas.Guess("U", 0.93f),
            stable = "U",
            alternatives = listOf(pe.uncp.senas.Guess("V", 0.04f), pe.uncp.senas.Guess("R", 0.02f)),
        )
        show {
            TranslateScreen(
                vm = vm,
                state = state,
                voiceOn = true,
                onSavePhrase = { _, _ -> },
                bottomInset = 16.dp,
                cameraLayer = {
                    // Stand-in for the live camera feed, which Robolectric cannot render.
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(androidx.compose.ui.graphics.Color(0xFF3A3550), androidx.compose.ui.graphics.Color(0xFF1C1A28)),
                            ),
                        ),
                    )
                },
            )
        }
        capture("00-traducir.png")
    }

    @Test
    fun practiceHub() {
        show { PracticeHubScreen(progress, mapOf("vowels" to 250), onStartPractice = {}, onSpeak = {}, bottomInset = 16.dp) }
        capture("04-practica.png")
    }

    @Test
    fun alphabet() {
        show { PracticeHubScreen(progress, emptyMap(), onStartPractice = {}, onSpeak = {}, bottomInset = 16.dp) }
        composeRule.onNodeWithText("Alfabeto LSP").performClick()
        capture("05-alfabeto.png")
    }

    @Test
    fun phrasesHistory() {
        show { PhrasesScreen(userId = 1, historyRepository = historyRepo, onSpeak = {}, bottomInset = 16.dp) }
        capture("06-historial.png")
    }

    @Test
    fun textToSigns() {
        show { PhrasesScreen(userId = 1, historyRepository = historyRepo, onSpeak = {}, bottomInset = 16.dp) }
        composeRule.onNodeWithText("Texto a señas").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("HOLA PERU")
        composeRule.onNodeWithText("Siguiente").performClick()
        composeRule.onNodeWithText("Siguiente").performClick()
        capture("07-texto-a-senas.png")
    }

    @Test
    fun progressDashboard() {
        show { ProgressDashboardScreen(progress = progress, recentSessions = sessions, bottomInset = 16.dp) }
        capture("08-progreso.png")
    }

    @Test
    fun profile() {
        show {
            ProfileSettingsScreen(user, progress, AppSettings(themeMode = ThemeMode.DARK), prefs, authRepo, {}, {}, {}, 16.dp)
        }
        capture("09-perfil.png")
    }

    @Test
    fun settingsLight() {
        show(ThemeMode.LIGHT) {
            ProfileSettingsScreen(user, progress, AppSettings(themeMode = ThemeMode.LIGHT, reminderEnabled = true, reminderHour = 19), prefs, authRepo, {}, {}, {}, 16.dp)
        }
        composeRule.onNodeWithText("Ajustes").performClick()
        composeRule.onNodeWithText("Ajustes").assertExists()
        capture("10-ajustes-claro.png")
    }

    private class FakeUserDao : UserDao {
        override suspend fun insert(user: UserEntity) = 1L
        override suspend fun update(user: UserEntity) {}
        override suspend fun findByDni(dni: String): UserEntity? = null
        override suspend fun findById(id: Long): UserEntity? = null
        override fun observeById(id: Long): Flow<UserEntity?> = MutableStateFlow(null)
        override suspend fun addXp(userId: Long, delta: Int) {}
        override suspend fun updateFullName(userId: Long, fullName: String) {}
    }

    private class FakeHistoryDao(items: List<TranslationHistoryEntity>) : HistoryDao {
        private val state = MutableStateFlow(items)
        override suspend fun insert(item: TranslationHistoryEntity) = 1L
        override fun observeAll(userId: Long): Flow<List<TranslationHistoryEntity>> = state
        override fun observeFavorites(userId: Long): Flow<List<TranslationHistoryEntity>> = state.map { l -> l.filter { it.isFavorite } }
        override suspend fun countForUser(userId: Long) = state.value.size
        override suspend fun setFavorite(id: Long, isFavorite: Boolean) {}
        override suspend fun deleteById(id: Long) {}
        override suspend fun clearNonFavorites(userId: Long) {}
    }

    private class FakeActivityDao : ActivityDayDao {
        override fun observeActivityDays(userId: Long): Flow<List<ActivityDayEntity>> = MutableStateFlow(emptyList())
        override suspend fun getDay(userId: Long, epochDay: Long): ActivityDayEntity? = null
        override suspend fun upsertDay(day: ActivityDayEntity) {}
    }
}
