package app.cobre.tv

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

internal class TvUpdateState(val manager: TvUpdateManager) {
    var available by mutableStateOf(manager.cached())
        private set
    var progress by mutableStateOf<Int?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var staged by mutableStateOf<File?>(null)
        private set
    var message by mutableStateOf("")
    var notes by mutableStateOf(manager.notesOnLaunch())
    private var shownVersion by mutableStateOf(manager.shownUpdateVersion())
    val notice: TvUpdate? get() = available?.takeUnless { it.version == shownVersion }

    fun markNoticeShown(version: String) {
        shownVersion = version
        manager.rememberUpdateNotice(version)
    }

    suspend fun check(force: Boolean) {
        if (checking || progress != null) return
        checking = true
        if (force) message = ""
        try {
            val found = manager.check(force)
            if (available != found) staged = null
            available = found
            if (force && found == null) message = "Esta é a versão mais recente disponível para a TV."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (force) message = error.message ?: "Não consegui consultar as versões."
        } finally {
            checking = false
        }
    }

    suspend fun download() {
        val update = available ?: return
        if (progress != null || checking) return
        message = ""
        staged = null
        progress = 0
        try {
            staged = manager.download(update) { progress = it }
            message = "APK verificado. Pronto para instalar."
        } catch (cancelled: CancellationException) {
            message = "Download cancelado."
            throw cancelled
        } catch (error: Exception) {
            message = error.message ?: "Não consegui preparar a atualização."
        } finally {
            progress = null
        }
    }

    fun dismissNotes() {
        manager.markCurrentNotesSeen()
        notes = null
    }
}

@Composable
internal fun rememberTvUpdateState(): TvUpdateState {
    val context = LocalContext.current.applicationContext
    val state = remember(context) { TvUpdateState(TvUpdateManager(context)) }
    LaunchedEffect(state) {
        delay(2_000)
        while (isActive) {
            state.check(force = false)
            delay(6 * 60 * 60 * 1000L)
        }
    }
    return state
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvUpdateControls(state: TvUpdateState) {
    val scope = rememberCoroutineScope()
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var showUpdateNotes by remember { mutableStateOf(false) }
    val install = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        state.message = if (state.manager.canInstall()) "Permissão concedida. Selecione Instalar atualização."
            else "O Android ainda não permite que o Cobre instale a atualização."
    }
    val update = state.available
    val progress = state.progress
    val staged = state.staged
    val busy = state.checking || progress != null
    if (update != null) {
        Text("Disponível · ${update.version} · ${(update.bytes + 1_048_575) / 1_048_576} MB", color = Copper2,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
    if (update != null && progress == null) {
        TvButton("Ver notas da atualização", { showUpdateNotes = true }, compact = true, icon = TvIcon.Info)
        if (showUpdateNotes) TvUpdateNotesDialog(update.version, update.notes) { showUpdateNotes = false }
    }
    if (progress != null) Text(if (progress >= 99) "Verificando APK…" else "Baixando · $progress%", color = Copper2, fontSize = 11.sp)
    if (state.message.isNotEmpty()) Text(state.message, color = TextPrimary, fontSize = 11.sp, lineHeight = 15.sp)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        when {
            progress != null -> TvButton("Cancelar download", { downloadJob?.cancel() }, compact = true, icon = TvIcon.Close)
            staged != null && update != null -> TvButton("Instalar atualização", {
                try {
                    if (!state.manager.canInstall()) {
                        permission.launch(state.manager.permissionIntent())
                    } else {
                        val intent = state.manager.installerIntent(staged)
                        state.manager.rememberNotes(update)
                        install.launch(intent)
                    }
                } catch (error: Exception) {
                    state.message = error.message ?: "O instalador do Android não abriu."
                }
            }, compact = true, primary = true, icon = TvIcon.Refresh, enabled = !busy)
            update != null -> TvButton("Baixar atualização", {
                downloadJob = scope.launch { state.download() }
            }, compact = true, primary = true, icon = TvIcon.Refresh, enabled = !busy)
        }
        if (progress == null) {
            TvButton(if (state.checking) "Buscando…" else "Buscar atualização", {
                scope.launch { state.check(force = true) }
            }, enabled = !busy, compact = true, icon = TvIcon.Refresh)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvUpdateAvailableDialog(version: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val dismissFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(.5f).background(Panel, RoundedCornerShape(18.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Atualização disponível", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("O Cobre TV $version já pode ser baixado.", color = Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TvButton("Agora não", onDismiss, compact = true, focusRequester = dismissFocus)
                TvButton("Ver atualização", onOpen, compact = true, primary = true, icon = TvIcon.Refresh)
            }
        }
        LaunchedEffect(Unit) { dismissFocus.requestFocus() }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvUpdateNotesDialog(version: String, notes: String, onDismiss: () -> Unit) {
    val closeFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(.56f).background(Panel, RoundedCornerShape(18.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Novidades do Cobre TV $version", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(tvReleaseNotes(notes), color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp,
                modifier = Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState()).focusable())
            TvButton("Fechar", onDismiss, compact = true, icon = TvIcon.Close, focusRequester = closeFocus)
        }
        LaunchedEffect(Unit) { closeFocus.requestFocus() }
    }
}

