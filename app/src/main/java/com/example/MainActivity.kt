package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.WeddingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Date
import android.app.DatePickerDialog
import androidx.compose.ui.window.Dialog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            MyApplicationTheme(darkTheme = false) {
                WeddingPlannerApp()
            }
        }
    }
}

// Format number into localized Sri Lankan Rupees (LKR)
fun formatLKR(amount: Double): String {
    val format = NumberFormat.getCurrencyInstance(Locale("en", "LK"))
    format.maximumFractionDigits = 0
    format.minimumFractionDigits = 0
    // Get formatted string, e.g. Rs 50,000, and convert it to match LKR standard representation
    val formatted = format.format(amount)
        .replace("LKR", "LKR ")
        .replace("Rs.", "LKR ")
        .replace("Rs", "LKR ")
    return formatted
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeddingPlannerApp(
    viewModel: WeddingViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val budgetCats by viewModel.budgetCategories.collectAsStateWithLifecycle()
    val budgetItems by viewModel.budgetItems.collectAsStateWithLifecycle()
    val itineraryCats by viewModel.itineraryCategories.collectAsStateWithLifecycle()
    val itineraryTasks by viewModel.itineraryTasks.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0: Budget, 1: Itinerary
    
    // Dialog control states
    var showEditItemDialog by remember { mutableStateOf<BudgetItemEntity?>(null) }
    var showRenameBudgetCategoryDialog by remember { mutableStateOf<String?>(null) }
    var showEditTaskDialog by remember { mutableStateOf<ItineraryTaskEntity?>(null) }
    var showRenameItineraryCategoryDialog by remember { mutableStateOf<String?>(null) }
    var showAddGenericDialog by remember { mutableStateOf(false) }

    // Reorder Dialog States
    var reorderBudgetCategorySeq by remember { mutableStateOf<BudgetCategoryEntity?>(null) }
    var reorderBudgetItemSeq by remember { mutableStateOf<BudgetItemEntity?>(null) }
    var reorderItineraryCategorySeq by remember { mutableStateOf<ItineraryCategoryEntity?>(null) }
    var reorderItineraryTaskSeq by remember { mutableStateOf<ItineraryTaskEntity?>(null) }

    val sharedPrefs = remember { context.getSharedPreferences("wedding_profile", Context.MODE_PRIVATE) }
    var profileName by remember { mutableStateOf(sharedPrefs.getString("profile_name", "Tharindu Nawod") ?: "Tharindu Nawod") }
    var profileImageUri by remember { mutableStateOf(sharedPrefs.getString("profile_image_uri", "") ?: "") }
    var showProfileDialog by remember { mutableStateOf(false) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Ignore if not takeable
            }
            profileImageUri = uri.toString()
            sharedPrefs.edit().putString("profile_image_uri", uri.toString()).apply()
        }
    }

    // Toast feedback listener
    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    // JSON export activity launcher
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                try {
                    val json = viewModel.getBackupJson()
                    val bytes = json.toByteArray(Charsets.UTF_8)
                    // "wt" mode explicitly truncates any existing file content to 0 before writing
                    var written = false
                    try {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                            outputStream.write(bytes)
                            outputStream.flush()
                            written = true
                        }
                    } catch (e: Exception) {
                        written = false
                    }

                    if (!written) {
                        // Fallback: truncate via ParcelFileDescriptor if provider doesn't support "wt" mode
                        context.contentResolver.openFileDescriptor(uri, "rwt")?.use { pfd ->
                            java.io.FileOutputStream(pfd.fileDescriptor).use { fos ->
                                fos.channel.truncate(0)
                                fos.write(bytes)
                                fos.flush()
                            }
                            written = true
                        }
                    }

                    if (!written) {
                        context.contentResolver.openOutputStream(uri, "w")?.use { outputStream ->
                            outputStream.write(bytes)
                            outputStream.flush()
                            written = true
                        }
                    }

                    if (written) {
                        scope.launch(Dispatchers.Main) {
                            viewModel.showToast("Perfect! Backup file saved successfully.")
                        }
                    } else {
                        throw IllegalStateException("Could not write to file.")
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    scope.launch(Dispatchers.Main) {
                        viewModel.showToast("Export failed: ${e.localizedMessage}")
                    }
                }
            }
        }
    }

    // JSON import activity launcher
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val jsonString = inputStream.bufferedReader().use { it.readText() }
                        scope.launch(Dispatchers.Main) {
                            viewModel.importBackupJson(jsonString) {
                                viewModel.showToast("All wedding data loaded!")
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    scope.launch(Dispatchers.Main) {
                        viewModel.showToast("Parsing failed: Make sure file is valid JSON.")
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_scaffold"),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = RosePrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Our Wedding Planner",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { showProfileDialog = true }
                            .testTag("profile_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (profileImageUri.isNotEmpty()) {
                            AsyncImage(
                                model = profileImageUri,
                                contentDescription = "Profile Picture",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(1.5.dp, RosePrimary, CircleShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            val initials = if (profileName.isNotBlank()) {
                                profileName.split(" ")
                                    .mapNotNull { it.firstOrNull()?.toString() }
                                    .take(2)
                                    .joinToString("")
                                    .uppercase()
                            } else "TN"
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(RosePrimary, CircleShape)
                            ) {
                                Text(
                                    text = initials,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Serif
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = RoseBackground,
                    titleContentColor = CharcoalDark
                )
            )
        },
        containerColor = RoseBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main tab content switcher
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = spring()) togetherWith fadeOut(animationSpec = spring())
                },
                label = "tab_fade"
            ) { targetTab ->
                when (targetTab) {
                    0 -> BudgetTrackerTab(
                        budgetCats = budgetCats,
                        budgetItems = budgetItems,
                        viewModel = viewModel,
                        onEditItem = { showEditItemDialog = it },
                        onRenameCategory = { showRenameBudgetCategoryDialog = it },
                        onLongClickBudgetItem = { reorderBudgetItemSeq = it },
                        onLongClickBudgetCategory = { reorderBudgetCategorySeq = it }
                    )
                    1 -> ItineraryTimelineTab(
                        itineraryCats = itineraryCats,
                        itineraryTasks = itineraryTasks,
                        viewModel = viewModel,
                        onRenameCategory = { showRenameItineraryCategoryDialog = it },
                        onEditTask = { showEditTaskDialog = it },
                        onLongClickItineraryTask = { reorderItineraryTaskSeq = it },
                        onLongClickItineraryCategory = { reorderItineraryCategorySeq = it }
                    )
                }
            }

            // BOTTOM SEGMENTED TAB SWITCH PILL
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 12.dp)
                    .widthIn(max = 450.dp)
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .shadow(12.dp, shape = CircleShape),
                shape = CircleShape,
                color = RoseBackground,
                border = BorderStroke(1.dp, RoseDivider)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Budget Tab Button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable { activeTab = 0 }
                            .background(if (activeTab == 0) RosePrimary else Color.Transparent)
                            .testTag("budget_tab_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wallet,
                                contentDescription = "Budget Tracker",
                                tint = if (activeTab == 0) Color.White else CharcoalMedium,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Budget",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeTab == 0) Color.White else CharcoalMedium
                                )
                            )
                        }
                    }

                    // Itinerary Tab Button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable { activeTab = 1 }
                            .background(if (activeTab == 1) RosePrimary else Color.Transparent)
                            .testTag("timeline_tab_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Itinerary Timeline",
                                tint = if (activeTab == 1) Color.White else CharcoalMedium,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Timeline",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeTab == 1) Color.White else CharcoalMedium
                                )
                            )
                        }
                    }
                }
            }

            // Floating Action Button
            FloatingActionButton(
                onClick = { showAddGenericDialog = true },
                containerColor = RosePrimary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 92.dp, end = 24.dp)
                    .size(56.dp)
                    .testTag("floating_add_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Entry",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    // --- Dialog implementations ---

    // 1. Edit Budget Item Dialog
    showEditItemDialog?.let { item ->
        var editName by remember { mutableStateOf(item.item) }
        var editCategory by remember { mutableStateOf(item.category) }
        var editCost by remember { mutableStateOf(item.cost.toString()) }
        var editStatus by remember { mutableStateOf(item.status) }
        var isMenuExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showEditItemDialog = null },
            containerColor = Color.White,
            titleContentColor = CharcoalDark,
            textContentColor = CharcoalDark,
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
            title = { Text("Edit Budget Item", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = CharcoalDark) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Category picker Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = editCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RosePrimary,
                                unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                                focusedLabelColor = RosePrimary,
                                unfocusedLabelColor = CharcoalMedium,
                                focusedTextColor = CharcoalDark,
                                unfocusedTextColor = CharcoalDark
                            ),
                            shape = RoundedCornerShape(16.dp),
                            trailingIcon = {
                                IconButton(onClick = { isMenuExpanded = !isMenuExpanded }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = RosePrimary)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        DropdownMenu(
                            expanded = isMenuExpanded,
                            onDismissRequest = { isMenuExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.9f).background(Color.White)
                        ) {
                            budgetCats.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name, color = CharcoalDark, fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        editCategory = cat.name
                                        isMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Item Name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                            focusedLabelColor = RosePrimary,
                            unfocusedLabelColor = CharcoalMedium,
                            focusedTextColor = CharcoalDark,
                            unfocusedTextColor = CharcoalDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editCost,
                        onValueChange = { editCost = it },
                        label = { Text("Cost (LKR)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                            focusedLabelColor = RosePrimary,
                            unfocusedLabelColor = CharcoalMedium,
                            focusedTextColor = CharcoalDark,
                            unfocusedTextColor = CharcoalDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editStatus,
                        onValueChange = { editStatus = it },
                        label = { Text("Status / Notes") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                            focusedLabelColor = RosePrimary,
                            unfocusedLabelColor = CharcoalMedium,
                            focusedTextColor = CharcoalDark,
                            unfocusedTextColor = CharcoalDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    onClick = {
                        val costVal = editCost.toDoubleOrNull() ?: 0.0
                        viewModel.updateBudgetItem(
                            id = item.id,
                            category = editCategory,
                            item = editName,
                            cost = costVal,
                            status = editStatus
                        )
                        showEditItemDialog = null
                    }
                ) {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium),
                    onClick = { showEditItemDialog = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Rename Budget Category Dialog
    showRenameBudgetCategoryDialog?.let { catName ->
        var newCatName by remember { mutableStateOf(catName) }
        AlertDialog(
            onDismissRequest = { showRenameBudgetCategoryDialog = null },
            containerColor = Color.White,
            titleContentColor = CharcoalDark,
            textContentColor = CharcoalDark,
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
            title = { Text("Rename Budget Category", fontFamily = FontFamily.Serif, color = CharcoalDark) },
            text = {
                OutlinedTextField(
                    value = newCatName,
                    onValueChange = { newCatName = it },
                    label = { Text("New Category Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RosePrimary,
                        unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                        focusedLabelColor = RosePrimary,
                        unfocusedLabelColor = CharcoalMedium,
                        focusedTextColor = CharcoalDark,
                        unfocusedTextColor = CharcoalDark
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    onClick = {
                        viewModel.renameBudgetCategory(catName, newCatName)
                        showRenameBudgetCategoryDialog = null
                    }
                ) {
                    Text("Rename", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium),
                    onClick = { showRenameBudgetCategoryDialog = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Edit Itinerary Task Dialog
    showEditTaskDialog?.let { task ->
        var editTaskString by remember { mutableStateOf(task.task) }
        AlertDialog(
            onDismissRequest = { showEditTaskDialog = null },
            containerColor = Color.White,
            titleContentColor = CharcoalDark,
            textContentColor = CharcoalDark,
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
            title = { Text("Edit Timeline Task", color = CharcoalDark) },
            text = {
                OutlinedTextField(
                    value = editTaskString,
                    onValueChange = { editTaskString = it },
                    label = { Text("Task Description") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RosePrimary,
                        unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                        focusedLabelColor = RosePrimary,
                        unfocusedLabelColor = CharcoalMedium,
                        focusedTextColor = CharcoalDark,
                        unfocusedTextColor = CharcoalDark
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    onClick = {
                        viewModel.updateItineraryTaskText(task, editTaskString)
                        showEditTaskDialog = null
                    }
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium),
                    onClick = { showEditTaskDialog = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Rename Itinerary Category Dialog
    showRenameItineraryCategoryDialog?.let { catName ->
        var newCatName by remember { mutableStateOf(catName) }
        AlertDialog(
            onDismissRequest = { showRenameItineraryCategoryDialog = null },
            containerColor = Color.White,
            titleContentColor = CharcoalDark,
            textContentColor = CharcoalDark,
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
            title = { Text("Rename Timeline Day", fontFamily = FontFamily.Serif, color = CharcoalDark) },
            text = {
                OutlinedTextField(
                    value = newCatName,
                    onValueChange = { newCatName = it },
                    label = { Text("New Category Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RosePrimary,
                        unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                        focusedLabelColor = RosePrimary,
                        unfocusedLabelColor = CharcoalMedium,
                        focusedTextColor = CharcoalDark,
                        unfocusedTextColor = CharcoalDark
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    onClick = {
                        viewModel.renameItineraryCategory(catName, newCatName)
                        showRenameItineraryCategoryDialog = null
                    }
                ) {
                    Text("Rename", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium),
                    onClick = { showRenameItineraryCategoryDialog = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. User Profile Dialog
    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = Color.White,
            titleContentColor = CharcoalDark,
            textContentColor = CharcoalDark,
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
            title = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "User Profile",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = CharcoalDark
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Profile Image Circle with camera edit overlay
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .clickable { pickImageLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (profileImageUri.isNotEmpty()) {
                            AsyncImage(
                                model = profileImageUri,
                                contentDescription = "Profile Picture",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(2.5.dp, Color(0xFF81C784), CircleShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFF3EFE9), CircleShape)
                                    .border(2.5.dp, Color(0xFF81C784), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = RosePrimary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                        }
                        
                        // Camera overlay circle badge
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .background(Color.White.copy(alpha = 0.85f), CircleShape)
                                .border(1.dp, Color.LightGray.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Change Picture",
                                tint = CharcoalDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Your Name field
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { newVal ->
                            profileName = newVal
                            sharedPrefs.edit().putString("profile_name", newVal).apply()
                        },
                        label = { Text("Your Name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = RoseDivider.copy(alpha = 0.8f),
                            focusedLabelColor = RosePrimary,
                            unfocusedLabelColor = CharcoalMedium,
                            focusedTextColor = CharcoalDark,
                            unfocusedTextColor = CharcoalDark
                        ),
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = CharcoalMedium,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Manage Data Label
                    Text(
                        text = "Manage Data",
                        style = MaterialTheme.typography.titleSmall,
                        color = CharcoalMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    // Two circular buttons: Export, Import
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Export button
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(Color.White, CircleShape)
                                    .border(1.dp, Color.LightGray.copy(alpha = 0.4f), CircleShape)
                                    .clickable {
                                        try {
                                            createDocumentLauncher.launch("wedding_planner_backup.json")
                                        } catch (e: Exception) {
                                            viewModel.showToast("Export failed: ${e.localizedMessage}")
                                        }
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = "Export Backup",
                                    tint = CharcoalDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Export",
                                fontSize = 12.sp,
                                color = CharcoalDark,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // 2. Import button
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(Color.White, CircleShape)
                                    .border(1.dp, Color.LightGray.copy(alpha = 0.4f), CircleShape)
                                    .clickable {
                                        openDocumentLauncher.launch(arrayOf("*/*"))
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = "Import Backup",
                                    tint = CharcoalDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Import",
                                fontSize = 12.sp,
                                color = CharcoalDark,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showProfileDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RosePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        )
    }

    if (reorderBudgetCategorySeq != null) {
        val cat = reorderBudgetCategorySeq!!
        ReorderDialog(
            title = "Reorder Category",
            subtitle = cat.name,
            onMoveUp = { viewModel.moveBudgetCategory(cat.name, up = true) },
            onMoveDown = { viewModel.moveBudgetCategory(cat.name, up = false) },
            onDismissRequest = { reorderBudgetCategorySeq = null }
        )
    }

    if (reorderBudgetItemSeq != null) {
        val item = reorderBudgetItemSeq!!
        ReorderDialog(
            title = "Reorder Expense Item",
            subtitle = item.item,
            onMoveUp = { viewModel.moveBudgetItem(item.id, up = true) },
            onMoveDown = { viewModel.moveBudgetItem(item.id, up = false) },
            onDismissRequest = { reorderBudgetItemSeq = null }
        )
    }

    if (reorderItineraryCategorySeq != null) {
        val cat = reorderItineraryCategorySeq!!
        ReorderDialog(
            title = "Reorder Milestone Day",
            subtitle = cat.name,
            onMoveUp = { viewModel.moveItineraryCategory(cat.name, up = true) },
            onMoveDown = { viewModel.moveItineraryCategory(cat.name, up = false) },
            onDismissRequest = { reorderItineraryCategorySeq = null }
        )
    }

    if (reorderItineraryTaskSeq != null) {
        val task = reorderItineraryTaskSeq!!
        ReorderDialog(
            title = "Reorder Timeline Task",
            subtitle = task.task,
            onMoveUp = { viewModel.moveItineraryTask(task.id, up = true) },
            onMoveDown = { viewModel.moveItineraryTask(task.id, up = false) },
            onDismissRequest = { reorderItineraryTaskSeq = null }
        )
    }

    if (showAddGenericDialog) {
        AddEntryDialog(
            activeTab = activeTab,
            budgetCats = budgetCats,
            itineraryCats = itineraryCats,
            viewModel = viewModel,
            onDismissRequest = { showAddGenericDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEntryDialog(
    activeTab: Int,
    budgetCats: List<BudgetCategoryEntity>,
    itineraryCats: List<ItineraryCategoryEntity>,
    viewModel: WeddingViewModel,
    onDismissRequest: () -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }

    // Budget entry inputs
    var isCategoryMenuExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("") }
    var newItemName by remember { mutableStateOf("") }
    var newItemCost by remember { mutableStateOf("") }
    var newItemStatus by remember { mutableStateOf("") }
    var newCategoryInputName by remember { mutableStateOf("") }

    // Itinerary entry inputs
    var isDayDropdownExpanded by remember { mutableStateOf(false) }
    var selectedDayCategory by remember { mutableStateOf("") }
    var newTaskDescription by remember { mutableStateOf("") }
    var newDayCategoryName by remember { mutableStateOf("") }

    // Initialize dropdown selections safely
    LaunchedEffect(budgetCats, itineraryCats) {
        if (selectedCategory.isEmpty() && budgetCats.isNotEmpty()) {
            selectedCategory = budgetCats.first().name
        }
        if (selectedDayCategory.isEmpty() && itineraryCats.isNotEmpty()) {
            selectedDayCategory = itineraryCats.first().name
        }
    }

    Dialog(onDismissRequest = onDismissRequest) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, RoseDivider),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Title
                Text(
                    text = if (activeTab == 0) "Add Budget Entry" else "Add Timeline Entry",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalDark
                    ),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Sub-tab selectors
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = RoseBackground,
                    border = BorderStroke(1.dp, RoseDivider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val firstTabLabel = if (activeTab == 0) "Expense Item" else "Timeline Task"
                        val secondTabLabel = if (activeTab == 0) "Category" else "Phase"

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selectedSubTab == 0) RosePrimary else Color.Transparent)
                                .clickable { selectedSubTab = 0 },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = firstTabLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedSubTab == 0) Color.White else CharcoalMedium
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selectedSubTab == 1) RosePrimary else Color.Transparent)
                                .clickable { selectedSubTab = 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = secondTabLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedSubTab == 1) Color.White else CharcoalMedium
                                )
                            )
                        }
                    }
                }

                // Content dependent on activeTab and selectedSubTab
                if (activeTab == 0) {
                    // Budget Input
                    if (selectedSubTab == 0) {
                        // Expense Item Add
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = selectedCategory.ifEmpty { "Select Category" },
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Category") },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = RosePrimary,
                                        unfocusedBorderColor = RoseDivider,
                                        focusedLabelColor = RosePrimary,
                                        unfocusedLabelColor = CharcoalMedium,
                                        focusedTextColor = CharcoalDark,
                                        unfocusedTextColor = CharcoalDark
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { isCategoryMenuExpanded = !isCategoryMenuExpanded }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = RosePrimary)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(
                                    expanded = isCategoryMenuExpanded,
                                    onDismissRequest = { isCategoryMenuExpanded = false },
                                    modifier = Modifier.fillMaxWidth(0.75f).background(Color.White)
                                ) {
                                    budgetCats.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat.name, fontWeight = FontWeight.Medium, color = CharcoalDark) },
                                            onClick = {
                                                selectedCategory = cat.name
                                                isCategoryMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = newItemName,
                                onValueChange = { newItemName = it },
                                label = { Text("Item Name") },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RosePrimary,
                                    unfocusedBorderColor = RoseDivider,
                                    focusedLabelColor = RosePrimary,
                                    unfocusedLabelColor = CharcoalMedium,
                                    focusedTextColor = CharcoalDark,
                                    unfocusedTextColor = CharcoalDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_item_name_input_dialog")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newItemCost,
                                    onValueChange = { newItemCost = it },
                                    label = { Text("Cost LKR") },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = RosePrimary,
                                        unfocusedBorderColor = RoseDivider,
                                        focusedLabelColor = RosePrimary,
                                        unfocusedLabelColor = CharcoalMedium,
                                        focusedTextColor = CharcoalDark,
                                        unfocusedTextColor = CharcoalDark
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f).testTag("new_item_cost_input_dialog")
                                )
                                OutlinedTextField(
                                    value = newItemStatus,
                                    onValueChange = { newItemStatus = it },
                                    label = { Text("Status / Notes") },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = RosePrimary,
                                        unfocusedBorderColor = RoseDivider,
                                        focusedLabelColor = RosePrimary,
                                        unfocusedLabelColor = CharcoalMedium,
                                        focusedTextColor = CharcoalDark,
                                        unfocusedTextColor = CharcoalDark
                                    ),
                                    modifier = Modifier.weight(1.2f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    val cost = newItemCost.toDoubleOrNull() ?: 0.0
                                    if (selectedCategory.isNotEmpty()) {
                                        viewModel.addBudgetItem(newItemName, selectedCategory, cost, newItemStatus)
                                        newItemName = ""
                                        newItemCost = ""
                                        newItemStatus = ""
                                        onDismissRequest()
                                    } else {
                                        viewModel.showToast("Please create a category first!")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("add_item_submit_button_dialog")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Wedding Expense", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Category Add
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newCategoryInputName,
                                onValueChange = { newCategoryInputName = it },
                                label = { Text("Category Name") },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RosePrimary,
                                    unfocusedBorderColor = RoseDivider,
                                    focusedLabelColor = RosePrimary,
                                    unfocusedLabelColor = CharcoalMedium,
                                    focusedTextColor = CharcoalDark,
                                    unfocusedTextColor = CharcoalDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_category_input_dialog"),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (newCategoryInputName.isNotBlank()) {
                                        viewModel.addBudgetCategory(newCategoryInputName)
                                        newCategoryInputName = ""
                                        onDismissRequest()
                                    } else {
                                        viewModel.showToast("Please enter a category name")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("add_category_submit_button_dialog")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Category", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Itinerary Input
                    if (selectedSubTab == 0) {
                        // Task Add
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = selectedDayCategory.ifEmpty { "Select Phase/Day" },
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Phase / Celebration Day") },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = RosePrimary,
                                        unfocusedBorderColor = RoseDivider,
                                        focusedLabelColor = RosePrimary,
                                        unfocusedLabelColor = CharcoalMedium,
                                        focusedTextColor = CharcoalDark,
                                        unfocusedTextColor = CharcoalDark
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { isDayDropdownExpanded = !isDayDropdownExpanded }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = RosePrimary)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(
                                    expanded = isDayDropdownExpanded,
                                    onDismissRequest = { isDayDropdownExpanded = false },
                                    modifier = Modifier.fillMaxWidth(0.75f).background(Color.White)
                                ) {
                                    itineraryCats.forEach { dayCat ->
                                        DropdownMenuItem(
                                            text = { Text(dayCat.name, fontWeight = FontWeight.Medium, color = CharcoalDark) },
                                            onClick = {
                                                selectedDayCategory = dayCat.name
                                                isDayDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = newTaskDescription,
                                onValueChange = { newTaskDescription = it },
                                label = { Text("Task Description") },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RosePrimary,
                                    unfocusedBorderColor = RoseDivider,
                                    focusedLabelColor = RosePrimary,
                                    unfocusedLabelColor = CharcoalMedium,
                                    focusedTextColor = CharcoalDark,
                                    unfocusedTextColor = CharcoalDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_task_description_input_dialog")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (selectedDayCategory.isNotEmpty()) {
                                        viewModel.addItineraryTask(newTaskDescription, selectedDayCategory)
                                        newTaskDescription = ""
                                        onDismissRequest()
                                    } else {
                                        viewModel.showToast("Please create a phase first!")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("add_task_submit_button_dialog")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Timeline Task", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Phase Add
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newDayCategoryName,
                                onValueChange = { newDayCategoryName = it },
                                label = { Text("Phase / Category Name") },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RosePrimary,
                                    unfocusedBorderColor = RoseDivider,
                                    focusedLabelColor = RosePrimary,
                                    unfocusedLabelColor = CharcoalMedium,
                                    focusedTextColor = CharcoalDark,
                                    unfocusedTextColor = CharcoalDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("new_day_category_input_dialog"),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (newDayCategoryName.isNotBlank()) {
                                        viewModel.addItineraryCategory(newDayCategoryName)
                                        newDayCategoryName = ""
                                        onDismissRequest()
                                    } else {
                                        viewModel.showToast("Please enter a phase name")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("add_day_category_submit_button_dialog")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Phase / Category", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== BUDGET TAB VIEW ====================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetTrackerTab(
    budgetCats: List<BudgetCategoryEntity>,
    budgetItems: List<BudgetItemEntity>,
    viewModel: WeddingViewModel,
    onEditItem: (BudgetItemEntity) -> Unit,
    onRenameCategory: (String) -> Unit,
    onLongClickBudgetItem: (BudgetItemEntity) -> Unit,
    onLongClickBudgetCategory: (BudgetCategoryEntity) -> Unit
) {
    // Math Total
    val totalEstimated = budgetItems.sumOf { it.cost }

    // Drag and Drop States
    var activeBudgetItemDragId by remember { mutableStateOf<String?>(null) }
    var budgetItemDragOffsetY by remember { mutableFloatStateOf(0f) }

    var activeBudgetCategoryDragId by remember { mutableStateOf<String?>(null) }
    var budgetCategoryDragOffsetY by remember { mutableFloatStateOf(0f) }

    var localBudgetItems by remember { mutableStateOf(budgetItems) }
    var localBudgetCategories by remember { mutableStateOf(budgetCats) }

    LaunchedEffect(budgetItems) {
        localBudgetItems = budgetItems
    }
    LaunchedEffect(budgetCats) {
        localBudgetCategories = budgetCats
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("budget_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Countdown Banner
        item {
            CountdownCard(viewModel = viewModel)
        }

        // Core Budget Card Hero Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_hero_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = RosePrimary),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = "ESTIMATED TOTAL BUDGET",
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatLKR(totalEstimated),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 34.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            ),
                            modifier = Modifier.testTag("total_budget_amount")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${budgetItems.size} Items Listed",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }
        }

        // List Categorized Expenses
        if (budgetCats.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SentimentDissatisfied,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No budget items yet. Create a category to start!",
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        localBudgetCategories.sortedBy { it.displayOrder }.forEach { cat ->
            val catItems = localBudgetItems.filter { it.category == cat.name }.sortedBy { it.displayOrder }
            val catSubtotal = catItems.sumOf { it.cost }

            item(key = "budget_cat_${cat.name}") {
                val isCatDragged = (cat.name == activeBudgetCategoryDragId)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, RoseDivider.copy(alpha = 0.8f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        BudgetCategoryHeaderRow(
                            cat = cat,
                            catSubtotal = catSubtotal,
                            onDelete = {
                                localBudgetCategories = localBudgetCategories.filter { it.name != cat.name }
                                localBudgetItems = localBudgetItems.filter { it.category != cat.name }
                                viewModel.deleteBudgetCategory(cat.name)
                            },
                            onRenameCategory = onRenameCategory,
                            isCurrentlyDragged = isCatDragged,
                            dragOffsetY = if (isCatDragged) budgetCategoryDragOffsetY else 0f,
                            onDragStart = { activeBudgetCategoryDragId = cat.name; budgetCategoryDragOffsetY = 0f },
                            onDrag = { dy, height ->
                                budgetCategoryDragOffsetY += dy
                                val list = localBudgetCategories.sortedBy { it.displayOrder }
                                val index = list.indexOfFirst { it.name == cat.name }
                                if (index != -1) {
                                    val threshold = if (height > 0f) height else 150f
                                    if (budgetCategoryDragOffsetY > threshold / 2f && index < list.size - 1) {
                                        val nextCat = list[index + 1]
                                        localBudgetCategories = localBudgetCategories.map { original ->
                                            when (original.name) {
                                                cat.name -> original.copy(displayOrder = nextCat.displayOrder)
                                                nextCat.name -> original.copy(displayOrder = cat.displayOrder)
                                                else -> original
                                            }
                                        }
                                        budgetCategoryDragOffsetY -= threshold
                                    } else if (budgetCategoryDragOffsetY < -threshold / 2f && index > 0) {
                                        val prevCat = list[index - 1]
                                        localBudgetCategories = localBudgetCategories.map { original ->
                                            when (original.name) {
                                                cat.name -> original.copy(displayOrder = prevCat.displayOrder)
                                                prevCat.name -> original.copy(displayOrder = cat.displayOrder)
                                                else -> original
                                            }
                                        }
                                        budgetCategoryDragOffsetY += threshold
                                    }
                                }
                            },
                            onDragEnd = {
                                viewModel.updateBudgetCategoryOrder(localBudgetCategories.sortedBy { it.displayOrder })
                                activeBudgetCategoryDragId = null
                                budgetCategoryDragOffsetY = 0f
                            }
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = RoseDivider.copy(alpha = 0.8f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (catItems.isEmpty()) {
                            Text(
                                text = "No items in this category yet.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.Gray),
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                            )
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                catItems.forEach { item ->
                                    key(item.id) {
                                        val isItemDragged = (item.id == activeBudgetItemDragId)
                                        BudgetItemRow(
                                            item = item,
                                            onDelete = {
                                                localBudgetItems = localBudgetItems.filter { it.id != item.id }
                                                viewModel.deleteBudgetItem(item.id)
                                            },
                                            onEditItem = onEditItem,
                                            isCurrentlyDragged = isItemDragged,
                                            dragOffsetY = if (isItemDragged) budgetItemDragOffsetY else 0f,
                                            onDragStart = { activeBudgetItemDragId = item.id; budgetItemDragOffsetY = 0f },
                                            onDrag = { dy, height ->
                                                budgetItemDragOffsetY += dy
                                                val currentItems = localBudgetItems.filter { it.category == item.category }.sortedBy { it.displayOrder }
                                                val index = currentItems.indexOfFirst { it.id == item.id }
                                                if (index != -1) {
                                                    val threshold = if (height > 0f) height else 150f
                                                    if (budgetItemDragOffsetY > threshold / 2f && index < currentItems.size - 1) {
                                                        val nextItem = currentItems[index + 1]
                                                        localBudgetItems = localBudgetItems.map { original ->
                                                            when (original.id) {
                                                                item.id -> original.copy(displayOrder = nextItem.displayOrder)
                                                                nextItem.id -> original.copy(displayOrder = item.displayOrder)
                                                                else -> original
                                                            }
                                                        }
                                                        budgetItemDragOffsetY -= threshold
                                                    } else if (budgetItemDragOffsetY < -threshold / 2f && index > 0) {
                                                        val prevItem = currentItems[index - 1]
                                                        localBudgetItems = localBudgetItems.map { original ->
                                                            when (original.id) {
                                                                item.id -> original.copy(displayOrder = prevItem.displayOrder)
                                                                prevItem.id -> original.copy(displayOrder = item.displayOrder)
                                                                else -> original
                                                            }
                                                        }
                                                        budgetItemDragOffsetY += threshold
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                viewModel.updateBudgetItemOrder(localBudgetItems.filter { it.category == item.category }.sortedBy { it.displayOrder })
                                                activeBudgetItemDragId = null
                                                budgetItemDragOffsetY = 0f
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== ITINERARY / TIMELINE TAB VIEW ====================
@Composable
fun ItineraryTimelineTab(
    itineraryCats: List<ItineraryCategoryEntity>,
    itineraryTasks: List<ItineraryTaskEntity>,
    viewModel: WeddingViewModel,
    onRenameCategory: (String) -> Unit,
    onEditTask: (ItineraryTaskEntity) -> Unit,
    onLongClickItineraryTask: (ItineraryTaskEntity) -> Unit,
    onLongClickItineraryCategory: (ItineraryCategoryEntity) -> Unit
) {
    // Math completed%
    val totalTasks = itineraryTasks.size
    val completedTasks = itineraryTasks.filter { it.done }.size
    val completionRatio = if (totalTasks > 0) completedTasks.toFloat() / totalTasks else 0f

    // Drag and Drop States
    var activeItineraryTaskDragId by remember { mutableStateOf<String?>(null) }
    var itineraryTaskDragOffsetY by remember { mutableFloatStateOf(0f) }

    var activeItineraryCategoryDragId by remember { mutableStateOf<String?>(null) }
    var itineraryCategoryDragOffsetY by remember { mutableFloatStateOf(0f) }

    var localItineraryTasks by remember { mutableStateOf(itineraryTasks) }
    var localItineraryCategories by remember { mutableStateOf(itineraryCats) }

    LaunchedEffect(itineraryTasks) {
        localItineraryTasks = itineraryTasks
    }
    LaunchedEffect(itineraryCats) {
        localItineraryCategories = itineraryCats
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("itinerary_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Countdown Banner
        item {
            CountdownCard(viewModel = viewModel)
        }

        // Progress Card Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, RoseDivider.copy(alpha = 0.8f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "WEDDING TIMELINE COMPARATOR",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RosePrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Our Timeline Progress",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { completionRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = RosePrimary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "$completedTasks of $totalTasks Tasks Finished (${(completionRatio * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.Gray,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }

        // Group Render
        if (itineraryCats.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SentimentDissatisfied,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No phases or celebration days yet. Add one using the floating action button below!",
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        localItineraryCategories.sortedBy { it.displayOrder }.forEach { dayCat ->
            val catTasks = localItineraryTasks.filter { it.day == dayCat.name }.sortedBy { it.displayOrder }

            item(key = "it_cat_${dayCat.name}") {
                val isCatDragged = (dayCat.name == activeItineraryCategoryDragId)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, RoseDivider.copy(alpha = 0.8f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        ItineraryCategoryHeaderRow(
                            dayCat = dayCat,
                            onDelete = {
                                localItineraryCategories = localItineraryCategories.filter { it.name != dayCat.name }
                                localItineraryTasks = localItineraryTasks.filter { it.day != dayCat.name }
                                viewModel.deleteItineraryCategory(dayCat.name)
                            },
                            onRenameCategory = onRenameCategory,
                            isCurrentlyDragged = isCatDragged,
                            dragOffsetY = if (isCatDragged) itineraryCategoryDragOffsetY else 0f,
                            onDragStart = { activeItineraryCategoryDragId = dayCat.name; itineraryCategoryDragOffsetY = 0f },
                            onDrag = { dy, height ->
                                itineraryCategoryDragOffsetY += dy
                                val list = localItineraryCategories.sortedBy { it.displayOrder }
                                val index = list.indexOfFirst { it.name == dayCat.name }
                                if (index != -1) {
                                    val threshold = if (height > 0f) height else 150f
                                    if (itineraryCategoryDragOffsetY > threshold / 2f && index < list.size - 1) {
                                        val nextCat = list[index + 1]
                                        localItineraryCategories = localItineraryCategories.map { original ->
                                            when (original.name) {
                                                dayCat.name -> original.copy(displayOrder = nextCat.displayOrder)
                                                nextCat.name -> original.copy(displayOrder = dayCat.displayOrder)
                                                else -> original
                                            }
                                        }
                                        itineraryCategoryDragOffsetY -= threshold
                                    } else if (itineraryCategoryDragOffsetY < -threshold / 2f && index > 0) {
                                        val prevCat = list[index - 1]
                                        localItineraryCategories = localItineraryCategories.map { original ->
                                            when (original.name) {
                                                dayCat.name -> original.copy(displayOrder = prevCat.displayOrder)
                                                prevCat.name -> original.copy(displayOrder = dayCat.displayOrder)
                                                else -> original
                                            }
                                        }
                                        itineraryCategoryDragOffsetY += threshold
                                    }
                                }
                            },
                            onDragEnd = {
                                viewModel.updateItineraryCategoryOrder(localItineraryCategories.sortedBy { it.displayOrder })
                                activeItineraryCategoryDragId = null
                                itineraryCategoryDragOffsetY = 0f
                            }
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = RoseDivider.copy(alpha = 0.8f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (catTasks.isEmpty()) {
                            Text(
                                text = "No tasks in this celebration phase yet.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.Gray),
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                            )
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                catTasks.forEach { task ->
                                    key(task.id) {
                                        val isTaskDragged = (task.id == activeItineraryTaskDragId)
                                        ItineraryTaskRow(
                                            task = task,
                                            viewModel = viewModel,
                                            onDelete = {
                                                localItineraryTasks = localItineraryTasks.filter { it.id != task.id }
                                                viewModel.deleteItineraryTask(task.id)
                                            },
                                            onEditTask = onEditTask,
                                            isCurrentlyDragged = isTaskDragged,
                                            dragOffsetY = if (isTaskDragged) itineraryTaskDragOffsetY else 0f,
                                            onDragStart = { activeItineraryTaskDragId = task.id; itineraryTaskDragOffsetY = 0f },
                                            onDrag = { dy, height ->
                                                itineraryTaskDragOffsetY += dy
                                                val currentTasks = localItineraryTasks.filter { it.day == task.day }.sortedBy { it.displayOrder }
                                                val index = currentTasks.indexOfFirst { it.id == task.id }
                                                if (index != -1) {
                                                    val threshold = if (height > 0f) height else 150f
                                                    if (itineraryTaskDragOffsetY > threshold / 2f && index < currentTasks.size - 1) {
                                                        val nextTask = currentTasks[index + 1]
                                                        localItineraryTasks = localItineraryTasks.map { original ->
                                                            when (original.id) {
                                                                task.id -> original.copy(displayOrder = nextTask.displayOrder)
                                                                nextTask.id -> original.copy(displayOrder = task.displayOrder)
                                                                else -> original
                                                            }
                                                        }
                                                        itineraryTaskDragOffsetY -= threshold
                                                    } else if (itineraryTaskDragOffsetY < -threshold / 2f && index > 0) {
                                                        val prevTask = currentTasks[index - 1]
                                                        localItineraryTasks = localItineraryTasks.map { original ->
                                                            when (original.id) {
                                                                task.id -> original.copy(displayOrder = prevTask.displayOrder)
                                                                prevTask.id -> original.copy(displayOrder = task.displayOrder)
                                                                else -> original
                                                            }
                                                        }
                                                        itineraryTaskDragOffsetY += threshold
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                viewModel.updateItineraryTaskOrder(localItineraryTasks.filter { it.day == task.day }.sortedBy { it.displayOrder })
                                                activeItineraryTaskDragId = null
                                                itineraryTaskDragOffsetY = 0f
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== APP COMPOSABLES EXTRAS ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountdownCard(viewModel: WeddingViewModel) {
    val context = LocalContext.current
    val targetMs by viewModel.weddingDateMillis.collectAsStateWithLifecycle()
    
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var diffMs by remember { mutableStateOf(0L) }
    
    LaunchedEffect(targetMs) {
        while (true) {
            val now = System.currentTimeMillis()
            diffMs = maxOf(0L, targetMs - now)
            kotlinx.coroutines.delay(1000L)
        }
    }
    
    val totalSeconds = diffMs / 1000
    val totalMinutes = totalSeconds / 60
    val totalHours = totalMinutes / 60
    val totalDays = totalHours / 24
    
    val months = totalDays / 30
    val days = totalDays % 30
    val hours = totalHours % 24
    val minutes = totalMinutes % 60
    
    val formattedDate = remember(targetMs) {
        SimpleDateFormat("MMMM dd, yyyy", Locale.US).format(Date(targetMs))
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("countdown_card")
            .clickable { showDatePickerDialog = true },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = RosePrimary),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Wedding Countdown",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFFFFD1D6),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.2f), shape = CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$totalDays DAYS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CountdownUnit(value = "%02d".format(months), label = "Mo", modifier = Modifier.weight(1f))
                CountdownUnit(value = "%02d".format(days), label = "Days", modifier = Modifier.weight(1f))
                CountdownUnit(value = "%02d".format(hours), label = "Hrs", modifier = Modifier.weight(1f))
                CountdownUnit(value = "%02d".format(minutes), label = "Min", modifier = Modifier.weight(1f))
            }
        }
    }

    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = targetMs)
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            viewModel.updateWeddingDate(it)
                        }
                        showDatePickerDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RosePrimary)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePickerDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium)
                ) {
                    Text("Cancel")
                }
            },
            colors = DatePickerDefaults.colors(
                containerColor = Color.White
            ),
            modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(28.dp))
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = Color.White,
                    titleContentColor = CharcoalDark,
                    headlineContentColor = CharcoalDark,
                    weekdayContentColor = CharcoalMedium,
                    subheadContentColor = CharcoalDark,
                    navigationContentColor = RosePrimary,
                    yearContentColor = CharcoalDark,
                    disabledYearContentColor = CharcoalLight,
                    currentYearContentColor = RosePrimary,
                    selectedYearContentColor = Color.White,
                    selectedYearContainerColor = RosePrimary,
                    dayContentColor = CharcoalDark,
                    disabledDayContentColor = CharcoalLight,
                    selectedDayContentColor = Color.White,
                    selectedDayContainerColor = RosePrimary,
                    todayContentColor = RosePrimary,
                    todayDateBorderColor = RosePrimary
                )
            )
        }
    }
}

@Composable
fun CountdownUnit(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    color = Color(0xFFFFD1D6),
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

fun getCategoryEmoji(category: String): String {
    val cat = category.lowercase().trim()
    return when {
        cat.contains("apparel") || cat.contains("cloth") || cat.contains("dress") || cat.contains("saree") || cat.contains("suit") -> "👗"
        cat.contains("venue") || cat.contains("reception") || cat.contains("hall") || cat.contains("hotel") -> "🏰"
        cat.contains("flor") || cat.contains("decor") || cat.contains("flower") -> "🌸"
        cat.contains("cater") || cat.contains("food") || cat.contains("cake") || cat.contains("drink") -> "🍰"
        cat.contains("photo") || cat.contains("video") || cat.contains("cam") -> "📸"
        cat.contains("music") || cat.contains("band") || cat.contains("dj") || cat.contains("song") -> "🎶"
        cat.contains("invit") || cat.contains("card") || cat.contains("print") -> "💌"
        cat.contains("ring") || cat.contains("jewel") -> "💍"
        cat.contains("make") || cat.contains("salon") || cat.contains("hair") || cat.contains("groom") -> "💄"
        else -> "✨"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BudgetItemRow(
    item: BudgetItemEntity,
    onDelete: () -> Unit,
    onEditItem: (BudgetItemEntity) -> Unit,
    isCurrentlyDragged: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var itemHeightPx by remember { mutableIntStateOf(0) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dismissStateRef = remember { arrayOf<SwipeToDismissBoxState?>(null) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.StartToEnd) {
                val state = dismissStateRef[0]
                val progress = state?.progress ?: 0f
                if (progress >= 0.5f) {
                    onDelete()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )
    dismissStateRef[0] = dismissState

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { itemHeightPx = it.height }
            .zIndex(if (isCurrentlyDragged) 10f else 1f)
            .graphicsLayer {
                translationY = if (isCurrentlyDragged) dragOffsetY else 0f
                scaleX = if (isCurrentlyDragged) 1.02f else 1f
                scaleY = if (isCurrentlyDragged) 1.02f else 1f
                shadowElevation = 0f
            }
            .pointerInput(item.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.y, itemHeightPx.toFloat())
                    }
                )
            }
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromEndToStart = false,
            enableDismissFromStartToEnd = true,
            backgroundContent = {
                val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Color(0xFFE11D48)
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(color)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color.White
                    )
                }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = if (isCurrentlyDragged) MaterialTheme.colorScheme.surfaceVariant else Color.White),
                border = BorderStroke(1.dp, if (isCurrentlyDragged) RosePrimary else RoseDivider.copy(alpha = 0.8f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditItem(item) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.item,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = CharcoalDark
                            )
                        )
                        if (item.status.isNotBlank()) {
                            Text(
                                text = item.status,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = CharcoalMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }

                    Text(
                        text = formatLKR(item.cost),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = RosePrimary
                        ),
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ItineraryTaskRow(
    task: ItineraryTaskEntity,
    viewModel: WeddingViewModel,
    onDelete: () -> Unit,
    onEditTask: (ItineraryTaskEntity) -> Unit,
    isCurrentlyDragged: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var itemHeightPx by remember { mutableIntStateOf(0) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dismissStateRef = remember { arrayOf<SwipeToDismissBoxState?>(null) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.StartToEnd) {
                val state = dismissStateRef[0]
                val progress = state?.progress ?: 0f
                if (progress >= 0.5f) {
                    onDelete()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )
    dismissStateRef[0] = dismissState

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { itemHeightPx = it.height }
            .zIndex(if (isCurrentlyDragged) 10f else 1f)
            .graphicsLayer {
                translationY = if (isCurrentlyDragged) dragOffsetY else 0f
                scaleX = if (isCurrentlyDragged) 1.02f else 1f
                scaleY = if (isCurrentlyDragged) 1.02f else 1f
                shadowElevation = 0f
            }
            .pointerInput(task.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.y, itemHeightPx.toFloat())
                    }
                )
            }
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromEndToStart = false,
            enableDismissFromStartToEnd = true,
            backgroundContent = {
                val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Color(0xFFE11D48)
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(color)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color.White
                    )
                }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = if (isCurrentlyDragged) MaterialTheme.colorScheme.surfaceVariant else Color.White),
                border = BorderStroke(1.dp, if (isCurrentlyDragged) RosePrimary else RoseDivider.copy(alpha = 0.8f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditTask(task) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.toggleItineraryTask(task) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (task.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                            contentDescription = if (task.done) "Uncheck" else "Check",
                            tint = if (task.done) RosePrimary else Color.LightGray,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Text(
                        text = task.task,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (task.done) FontWeight.Normal else FontWeight.Bold,
                            color = if (task.done) Color.LightGray else CharcoalDark,
                            textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BudgetCategoryHeaderRow(
    cat: BudgetCategoryEntity,
    catSubtotal: Double,
    onDelete: () -> Unit,
    onRenameCategory: (String) -> Unit,
    isCurrentlyDragged: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var itemHeightPx by remember { mutableIntStateOf(0) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dismissStateRef = remember { arrayOf<SwipeToDismissBoxState?>(null) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.StartToEnd) {
                val state = dismissStateRef[0]
                val progress = state?.progress ?: 0f
                if (progress >= 0.5f) {
                    onDelete()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )
    dismissStateRef[0] = dismissState

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { itemHeightPx = it.height }
            .zIndex(if (isCurrentlyDragged) 10f else 1f)
            .graphicsLayer {
                translationY = if (isCurrentlyDragged) dragOffsetY else 0f
                scaleX = if (isCurrentlyDragged) 1.02f else 1f
                scaleY = if (isCurrentlyDragged) 1.02f else 1f
                shadowElevation = 0f
            }
            .pointerInput(cat.name) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.y, itemHeightPx.toFloat())
                    }
                )
            }
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromEndToStart = false,
            enableDismissFromStartToEnd = true,
            backgroundContent = {
                val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Color(0xFFE11D48)
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(color)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color.White
                    )
                }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isCurrentlyDragged) MaterialTheme.colorScheme.surfaceVariant else Color.White, RoundedCornerShape(12.dp))
                    .clickable { onRenameCategory(cat.name) }
                    .padding(vertical = 12.dp, horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            color = RosePrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatLKR(catSubtotal),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RosePrimary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ItineraryCategoryHeaderRow(
    dayCat: ItineraryCategoryEntity,
    onDelete: () -> Unit,
    onRenameCategory: (String) -> Unit,
    isCurrentlyDragged: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var itemHeightPx by remember { mutableIntStateOf(0) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dismissStateRef = remember { arrayOf<SwipeToDismissBoxState?>(null) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.StartToEnd) {
                val state = dismissStateRef[0]
                val progress = state?.progress ?: 0f
                if (progress >= 0.5f) {
                    onDelete()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )
    dismissStateRef[0] = dismissState

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { itemHeightPx = it.height }
            .zIndex(if (isCurrentlyDragged) 10f else 1f)
            .graphicsLayer {
                translationY = if (isCurrentlyDragged) dragOffsetY else 0f
                scaleX = if (isCurrentlyDragged) 1.02f else 1f
                scaleY = if (isCurrentlyDragged) 1.02f else 1f
                shadowElevation = 0f
            }
            .pointerInput(dayCat.name) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.y, itemHeightPx.toFloat())
                    }
                )
            }
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromEndToStart = false,
            enableDismissFromStartToEnd = true,
            backgroundContent = {
                val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Color(0xFFE11D48)
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(color)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color.White
                    )
                }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isCurrentlyDragged) MaterialTheme.colorScheme.surfaceVariant else Color.White, RoundedCornerShape(12.dp))
                    .clickable { onRenameCategory(dayCat.name) }
                    .padding(vertical = 12.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dayCat.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = RosePrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ReorderDialog(
    title: String,
    subtitle: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalDark
                    )
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(color = CharcoalMedium)
                    )
                }
            }
        },
        text = {
            Text(
                text = "Use the buttons below to change this item's position up or down.",
                style = MaterialTheme.typography.bodyMedium.copy(color = CharcoalMedium)
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onMoveUp()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Move Up", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onMoveDown()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Move Down", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                colors = ButtonDefaults.textButtonColors(contentColor = CharcoalMedium),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", fontWeight = FontWeight.Medium)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.border(1.dp, RoseDivider.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
    )
}
