package com.sohan.hscstudylibrary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudyApp() }
    }
}

data class StudyPdf(val title: String, val subject: String, val uri: String)

// Prototype lock only: anyone who unpacks the APK can read this value.
private const val ADMIN_CODE = "55007"
private val subjects = listOf("Physics", "Chemistry", "Math", "English", "Other")

private val navy = Color(0xFF0B1534)
private val blue = Color(0xFF355CFF)
private val violet = Color(0xFF7B61FF)
private val bg = Color(0xFFF4F6FF)
private val muted = Color(0xFF67718A)

private fun loadLibrary(context: Context): List<StudyPdf> = try {
    val saved = context.getSharedPreferences("library", Context.MODE_PRIVATE).getString("pdfs", "[]")
    val array = JSONArray(saved ?: "[]")
    List(array.length()) { i ->
        val o = array.getJSONObject(i)
        StudyPdf(o.getString("title"), o.getString("subject"), o.getString("uri"))
    }
} catch (_: Exception) {
    emptyList()
}

private fun saveLibrary(context: Context, pdfs: List<StudyPdf>) {
    val array = JSONArray()
    pdfs.forEach { array.put(JSONObject().put("title", it.title).put("subject", it.subject).put("uri", it.uri)) }
    context.getSharedPreferences("library", Context.MODE_PRIVATE).edit().putString("pdfs", array.toString()).apply()
}

private fun fileName(context: Context, uri: Uri): String {
    val name = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
    return name?.removeSuffix(".pdf") ?: "Imported PDF"
}

private fun openPdf(context: Context, pdf: StudyPdf) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(pdf.uri), "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open it. Check that a PDF reader is installed and the file still exists.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun StudyApp() {
    val context = LocalContext.current
    var pdfs by remember { mutableStateOf(loadLibrary(context)) }
    var admin by rememberSaveable { mutableStateOf(false) }
    var showCode by rememberSaveable { mutableStateOf(false) }
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTitle by rememberSaveable { mutableStateOf("") }

    fun update(list: List<StudyPdf>) {
        pdfs = list
        saveLibrary(context, list)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            pendingTitle = fileName(context, uri)
            pendingUri = uri.toString()
        }
    }

    BackHandler(enabled = admin) { admin = false }

    MaterialTheme(colorScheme = lightColorScheme(primary = blue, secondary = violet, background = bg, surface = Color.White)) {
        Scaffold(containerColor = bg, bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(selected = !admin, onClick = { admin = false },
                    icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Library") })
                NavigationBarItem(selected = admin, onClick = { if (!admin) showCode = true },
                    icon = { Icon(Icons.Rounded.Lock, null) }, label = { Text("Admin") })
            }
        }) { padding ->
            AnimatedContent(
                targetState = admin,
                modifier = Modifier.padding(padding),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen"
            ) { isAdmin ->
                if (isAdmin) {
                    AdminScreen(
                        pdfs = pdfs,
                        onUpload = { picker.launch(arrayOf("application/pdf")) },
                        onRemove = { pdf ->
                            update(pdfs - pdf)
                            if (pdfs.none { it.uri == pdf.uri }) {
                                try {
                                    context.contentResolver.releasePersistableUriPermission(
                                        Uri.parse(pdf.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                } else {
                    LibraryScreen(pdfs, onOpen = { openPdf(context, it) })
                }
            }
        }

        if (showCode) {
            CodeDialog(
                onDismiss = { showCode = false },
                onUnlock = { admin = true; showCode = false }
            )
        }

        pendingUri?.let { uri ->
            AddDialog(
                title = pendingTitle,
                onTitle = { pendingTitle = it },
                onDismiss = { pendingUri = null },
                onSave = { subject ->
                    update(listOf(StudyPdf(pendingTitle.trim(), subject, uri)) + pdfs.filter { it.uri != uri })
                    pendingUri = null
                }
            )
        }
    }
}

@Composable
fun LibraryScreen(pdfs: List<StudyPdf>, onOpen: (StudyPdf) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    val filtered = pdfs.filter { (category == "All" || it.subject == category) && it.title.contains(query.trim(), true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("HSC Study Library", fontWeight = FontWeight.Black, color = navy, fontSize = 24.sp)
            Text("Your study library, offline ✨", color = muted, fontSize = 13.sp)
        }
        item {
            Column(Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(navy, blue, violet)), RoundedCornerShape(26.dp))
                .padding(22.dp)) {
                Text("STUDY SMARTER", color = Color.White.copy(alpha = .75f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Everything you need\nfor your HSC.", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("Search your PDFs…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                    }
                }
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("All") + subjects).forEach { name ->
                    FilterChip(selected = category == name, onClick = { category = name }, label = { Text(name) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                Text(
                    if (pdfs.isEmpty()) "No PDFs yet. Open the Admin tab to add one." else "No PDFs match your search.",
                    color = muted
                )
            }
        }
        items(filtered, key = { it.uri }) { pdf ->
            PdfCard(pdf, onClick = { onOpen(pdf) })
        }
    }
}

@Composable
fun PdfCard(pdf: StudyPdf, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    Surface(color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFE84D64), modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(pdf.title, fontWeight = FontWeight.Bold, color = navy)
                Text(pdf.subject, color = muted, fontSize = 12.sp)
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Delete, "Remove", tint = muted) }
            }
        }
    }
}

@Composable
fun AdminScreen(pdfs: List<StudyPdf>, onUpload: () -> Unit, onRemove: (StudyPdf) -> Unit) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Admin dashboard", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = navy)
            Text("PDFs are added on this phone only.", color = muted)
        }
        item {
            Button(onClick = onUpload, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                Text("Add PDF")
            }
        }
        items(pdfs, key = { it.uri }) { pdf ->
            PdfCard(pdf, onClick = { openPdf(context, pdf) }, onRemove = { onRemove(pdf) })
        }
    }
}

@Composable
fun CodeDialog(onDismiss: () -> Unit, onUnlock: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Admin access") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it; wrong = false },
                singleLine = true,
                isError = wrong,
                label = { Text(if (wrong) "Wrong code" else "Admin code") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )
        },
        confirmButton = {
            TextButton(onClick = { if (code == ADMIN_CODE) onUnlock() else { wrong = true; code = "" } }) { Text("Unlock") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AddDialog(title: String, onTitle: (String) -> Unit, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var subject by rememberSaveable { mutableStateOf(subjects.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add PDF") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = onTitle, singleLine = true, label = { Text("Title") })
                Spacer(Modifier.height(8.dp))
                subjects.forEach { name ->
                    Row(Modifier.fillMaxWidth().clickable { subject = name }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = subject == name, onClick = { subject = name })
                        Text(name)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSave(subject) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
