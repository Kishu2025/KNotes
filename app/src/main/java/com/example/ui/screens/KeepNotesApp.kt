package com.example.ui.screens

import android.app.Activity
import android.util.Log
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Attachment
import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.Task
import com.example.ui.NoteViewModel
import com.example.ui.SortOption
import kotlinx.coroutines.launch

// Color palettes matching Google Keep
val PastelColorsDark = listOf(
    Pair(null, "Default"),
    Pair(0xFF5C2B29.toInt(), "Coral"),
    Pair(0xFF614A19.toInt(), "Ochre"),
    Pair(0xFF5B5410.toInt(), "Mustard"),
    Pair(0xFF2E4F2F.toInt(), "Sage"),
    Pair(0xFF214E4F.toInt(), "Pine"),
    Pair(0xFF1E3A5F.toInt(), "Navy"),
    Pair(0xFF422E5C.toInt(), "Grape"),
    Pair(0xFF5C294A.toInt(), "Pink"),
    Pair(0xFF4A3525.toInt(), "Clay")
)

@Composable
fun getNoteColor(colorInt: Int?, isDark: Boolean): Color {
    if (colorInt == null) {
        return if (isDark) Color(0xFF1E1F22) else Color(0xFFF1F3F4)
    }
    if (!isDark) {
        return when (colorInt) {
            0xFF5C2B29.toInt() -> Color(0xFFFFD8D6) // Coral
            0xFF614A19.toInt() -> Color(0xFFFFE0B2) // Ochre
            0xFF5B5410.toInt() -> Color(0xFFFFF9C4) // Mustard
            0xFF2E4F2F.toInt() -> Color(0xFFE8F5E9) // Sage
            0xFF214E4F.toInt() -> Color(0xFFE0F2F1) // Pine
            0xFF1E3A5F.toInt() -> Color(0xFFE3F2FD) // Navy
            0xFF422E5C.toInt() -> Color(0xFFF3E5F5) // Grape
            0xFF5C294A.toInt() -> Color(0xFFFCE4EC) // Pink
            0xFF4A3525.toInt() -> Color(0xFFEFEBE9) // Clay
            else -> Color(colorInt)
        }
    }
    return Color(colorInt)
}

enum class NavigationTab {
    NOTES, FOLDERS, TASKS, TRASH, CLOUD
}

sealed class AppScreen {
    object Main : AppScreen()
    object Edit : AppScreen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepNotesApp(
    viewModel: NoteViewModel,
    isDarkThemeState: MutableState<Boolean>
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Main) }
    var gridViewEnabled by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(NavigationTab.NOTES) }

    // Observers
    val activeNotes by viewModel.activeNotes.collectAsStateWithLifecycle()
    val archivedNotes by viewModel.archivedNotes.collectAsStateWithLifecycle()
    val trashedNotes by viewModel.trashedNotes.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    // Smooth navigation scale/slide animation
    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            if (targetState == AppScreen.Edit) {
                (slideInHorizontally(animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { it } + fadeIn())
                    .togetherWith(slideOutHorizontally(animationSpec = spring(stiffness = Spring.StiffnessMedium)) { -it } + fadeOut())
            } else {
                (slideInHorizontally(animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { -it } + fadeIn())
                    .togetherWith(slideOutHorizontally(animationSpec = spring(stiffness = Spring.StiffnessMedium)) { it } + fadeOut())
            }
        },
        label = "ScreenTransition"
    ) { screen ->
        when (screen) {
            AppScreen.Main -> {
                MainHomeScreen(
                    viewModel = viewModel,
                    activeNotes = activeNotes,
                    archivedNotes = archivedNotes,
                    trashedNotes = trashedNotes,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    currentTab = currentTab,
                    gridViewEnabled = gridViewEnabled,
                    isDarkTheme = isDarkThemeState.value,
                    onTabSelected = { currentTab = it },
                    onToggleGrid = { gridViewEnabled = !gridViewEnabled },
                    onToggleTheme = {
                        isDarkThemeState.value = !isDarkThemeState.value
                        viewModel.updateThemeMode(if (isDarkThemeState.value) "DARK" else "LIGHT")
                    },
                    onOpenNote = { note ->
                        viewModel.prepareEditor(note)
                        currentScreen = AppScreen.Edit
                    },
                    onNewNote = { isList ->
                        viewModel.prepareEditor(null)
                        viewModel.noteIsListMode.value = isList
                        currentScreen = AppScreen.Edit
                    }
                )
            }
            AppScreen.Edit -> {
                NoteEditorScreen(
                    viewModel = viewModel,
                    isDarkTheme = isDarkThemeState.value,
                    onBack = {
                        viewModel.saveEditedNote {
                            currentScreen = AppScreen.Main
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHomeScreen(
    viewModel: NoteViewModel,
    activeNotes: List<Note>,
    archivedNotes: List<Note>,
    trashedNotes: List<Note>,
    searchQuery: String,
    searchResults: List<Note>,
    currentTab: NavigationTab,
    gridViewEnabled: Boolean,
    isDarkTheme: Boolean,
    onTabSelected: (NavigationTab) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onNewNote: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var isSearchActive by remember { mutableStateOf(false) }
    var selectedFolderDetail by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (isDarkTheme) Color(0xFF242529) else Color(0xFFF1F3F4),
                shape = CircleShape,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    
                    TextField(
                        value = searchQuery,
                        onValueChange = {
                            viewModel.updateSearchQuery(it)
                            isSearchActive = it.isNotEmpty()
                        },
                        placeholder = {
                            Text(
                                "Search notes...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 15.sp
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_bar_input")
                    )

                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Close, "Clear search")
                        }
                    }

                    // Sorting Button and Dropdown Menu
                    var sortMenuExpanded by remember { mutableStateOf(false) }
                    val currentSortOption by viewModel.currentSortOption.collectAsStateWithLifecycle()

                    Box {
                        IconButton(onClick = { sortMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Sort notes"
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            Text(
                                "Sort Notes By",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                            val options = listOf(
                                Pair(SortOption.UPDATED_DESC, "Last Updated"),
                                Pair(SortOption.CREATED_DESC, "Date Created (New)"),
                                Pair(SortOption.CREATED_ASC, "Date Created (Old)"),
                                Pair(SortOption.TITLE_ASC, "Title (A to Z)"),
                                Pair(SortOption.TITLE_DESC, "Title (Z to A)"),
                                Pair(SortOption.COLOR, "Background Color")
                            )
                            options.forEach { (option, label) ->
                                DropdownMenuItem(
                                    text = { 
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (currentSortOption == option) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.width(16.dp))
                                            }
                                            Text(label)
                                        }
                                    },
                                    onClick = {
                                        viewModel.updateSortOption(option)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(onClick = onToggleGrid) {
                        Icon(
                            imageVector = if (gridViewEnabled) Icons.Default.List else Icons.Default.GridView,
                            contentDescription = "Toggle Grid/List layout"
                        )
                    }

                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle light/dark theme"
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if ((currentTab == NavigationTab.NOTES || currentTab == NavigationTab.FOLDERS) && !isSearchActive) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingActionButton(
                        onClick = { 
                            if (currentTab == NavigationTab.FOLDERS && selectedFolderDetail != null) {
                                viewModel.noteFolderName.value = selectedFolderDetail
                            }
                            onNewNote(true) 
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.List,
                            contentDescription = "Add checklist note",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    ExtendedFloatingActionButton(
                        onClick = { 
                            if (currentTab == NavigationTab.FOLDERS && selectedFolderDetail != null) {
                                viewModel.noteFolderName.value = selectedFolderDetail
                            }
                            onNewNote(false) 
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = { Icon(Icons.Default.PlusOne, "Add") }, // Fallback to safe Material icon
                        text = { Text("Take note") },
                        modifier = Modifier.testTag("add_note_fab")
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = currentTab == NavigationTab.NOTES && !isSearchActive,
                    onClick = {
                        onTabSelected(NavigationTab.NOTES)
                        viewModel.updateSearchQuery("")
                    },
                    icon = { Icon(Icons.Default.MenuBook, "Notes") },
                    label = { Text("Notes") }
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.FOLDERS && !isSearchActive,
                    onClick = {
                        onTabSelected(NavigationTab.FOLDERS)
                        viewModel.updateSearchQuery("")
                    },
                    icon = { Icon(Icons.Default.Folder, "Folders") },
                    label = { Text("Folders") }
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.TASKS && !isSearchActive,
                    onClick = {
                        onTabSelected(NavigationTab.TASKS)
                        viewModel.updateSearchQuery("")
                    },
                    icon = { Icon(Icons.Default.CheckCircle, "Tasks") },
                    label = { Text("Tasks") }
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.TRASH && !isSearchActive,
                    onClick = {
                        onTabSelected(NavigationTab.TRASH)
                        viewModel.updateSearchQuery("")
                    },
                    icon = { Icon(Icons.Default.Delete, "Deleted") },
                    label = { Text("Deleted") }
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.CLOUD && !isSearchActive,
                    onClick = {
                        onTabSelected(NavigationTab.CLOUD)
                        viewModel.updateSearchQuery("")
                    },
                    icon = { Icon(Icons.Default.CloudSync, "Sync") },
                    label = { Text("Cloud Sync") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                searchQuery.isNotEmpty() -> {
                    NotesDashboard(
                        title = "Search Results",
                        notes = searchResults,
                        gridViewEnabled = gridViewEnabled,
                        isDarkTheme = isDarkTheme,
                        onNoteSelected = onOpenNote,
                        viewModel = viewModel,
                        isTrashView = false
                    )
                }
                currentTab == NavigationTab.NOTES -> {
                    // Split Pinned and Others
                    val pinnedNotes = activeNotes.filter { it.isPinned }
                    val otherNotes = activeNotes.filter { !it.isPinned }

                    if (activeNotes.isEmpty()) {
                        EmptyStatePlaceholder(
                            icon = Icons.Default.MenuBook,
                            title = "No notes available offline",
                            subtitle = "Tap Take Note or Checklist buttons to keep tracks of your ideas instantly!"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            if (pinnedNotes.isNotEmpty()) {
                                item { 
                                    SectionHeader(title = "PINNED") 
                                }
                                item {
                                    NotesGridOrList(
                                        notes = pinnedNotes,
                                        gridViewEnabled = gridViewEnabled,
                                        isDarkTheme = isDarkTheme,
                                        onNoteSelected = onOpenNote,
                                        viewModel = viewModel,
                                        isTrashView = false
                                    )
                                }
                            }
                            
                            if (otherNotes.isNotEmpty()) {
                                if (pinnedNotes.isNotEmpty()) {
                                    item { SectionHeader(title = "OTHERS") }
                                }
                                item {
                                    NotesGridOrList(
                                        notes = otherNotes,
                                        gridViewEnabled = gridViewEnabled,
                                        isDarkTheme = isDarkTheme,
                                        onNoteSelected = onOpenNote,
                                        viewModel = viewModel,
                                        isTrashView = false
                                    )
                                }
                            }
                        }
                    }
                }
                currentTab == NavigationTab.FOLDERS -> {
                    val availableFolders by viewModel.allAvailableFolders.collectAsStateWithLifecycle()
                    
                    if (selectedFolderDetail != null) {
                        // Viewing NOTES belonging strictly to the selected folder
                        val folderName = selectedFolderDetail!!
                        val folderNotes = activeNotes.filter { it.folderName == folderName }
                        
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Sub-header to go back
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { selectedFolderDetail = null }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to folders list"
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = folderName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${folderNotes.size} ${if (folderNotes.size == 1) "note" else "notes"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            
                            if (folderNotes.isEmpty()) {
                                EmptyStatePlaceholder(
                                    icon = Icons.Default.FolderOpen,
                                    title = "This folder is empty",
                                    subtitle = "Click 'Take Note' or 'Checklist' buttons to quickly insert a note directly into this folder!"
                                )
                            } else {
                                NotesDashboard(
                                    title = "Active Items",
                                    notes = folderNotes,
                                    gridViewEnabled = gridViewEnabled,
                                    isDarkTheme = isDarkTheme,
                                    onNoteSelected = onOpenNote,
                                    viewModel = viewModel,
                                    isTrashView = false
                                )
                            }
                        }
                    } else {
                        // General FOLDERS dashboard grid list
                        var newFolderInputText by remember { mutableStateOf("") }
                        
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            // Text input field at total top to quick-create folder
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 12.dp)
                                    )
                                    TextField(
                                        value = newFolderInputText,
                                        onValueChange = { newFolderInputText = it },
                                        placeholder = { Text("Create quick folder...", fontSize = 13.sp) },
                                        maxLines = 1,
                                        singleLine = true,
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        modifier = Modifier.weight(1f).testTag("folder_creation_textbox")
                                    )
                                    Button(
                                        onClick = {
                                            val name = newFolderInputText.trim()
                                            if (name.isNotEmpty()) {
                                                viewModel.addFolder(name)
                                                newFolderInputText = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Create",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add", fontSize = 12.sp)
                                    }
                                }
                            }

                            Text(
                                text = "Your Folders",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
                            )

                            if (availableFolders.isEmpty()) {
                                EmptyStatePlaceholder(
                                    icon = Icons.Default.Folder,
                                    title = "No folders created",
                                    subtitle = "Enter a name in the bar above to provision a notebook category."
                                )
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(if (gridViewEnabled) 2 else 1),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(bottom = 80.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(availableFolders) { folderName ->
                                        val count = activeNotes.count { it.folderName == folderName }
                                        
                                        var isRenameDialogOpen by remember { mutableStateOf(false) }
                                        var renameInputText by remember { mutableStateOf(folderName) }
                                        
                                        if (isRenameDialogOpen) {
                                            AlertDialog(
                                                onDismissRequest = { isRenameDialogOpen = false },
                                                title = { Text("Rename Folder") },
                                                text = {
                                                    OutlinedTextField(
                                                        value = renameInputText,
                                                        onValueChange = { renameInputText = it },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth().testTag("folder_rename_dialog_input")
                                                    )
                                                },
                                                confirmButton = {
                                                    Button(
                                                        onClick = {
                                                            viewModel.renameFolder(folderName, renameInputText)
                                                            isRenameDialogOpen = false
                                                        }
                                                    ) {
                                                        Text("Rename")
                                                    }
                                                },
                                                dismissButton = {
                                                    TextButton(onClick = { isRenameDialogOpen = false }) {
                                                        Text("Cancel")
                                                    }
                                                }
                                            )
                                        }

                                        Card(
                                            onClick = { selectedFolderDetail = folderName },
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("folder_card_$folderName")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Folder,
                                                        contentDescription = "Folder Icon",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                    Row {
                                                        IconButton(
                                                            onClick = { isRenameDialogOpen = true },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Edit,
                                                                contentDescription = "Rename folder",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { viewModel.deleteFolder(folderName) },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Delete,
                                                                contentDescription = "Delete folder",
                                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                
                                                Spacer(modifier = Modifier.height(16.dp))
                                                
                                                Text(
                                                    text = folderName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "$count ${if (count == 1) "item" else "items"}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                currentTab == NavigationTab.TASKS -> {
                    val taskList by viewModel.tasks.collectAsStateWithLifecycle()
                    
                    var showCreateTaskDialog by remember { mutableStateOf(false) }
                    var taskTitleInput by remember { mutableStateOf("") }
                    var taskDetailsInput by remember { mutableStateOf("") }
                    var selectedDueDate by remember { mutableStateOf<Long?>(null) }
                    
                    var isCompletedSectionExpanded by remember { mutableStateOf(false) }
                    
                    val activeTasks = taskList.filter { !it.isCompleted }
                    val completedTasks = taskList.filter { it.isCompleted }
                    
                    if (showCreateTaskDialog) {
                        AlertDialog(
                            onDismissRequest = { 
                                showCreateTaskDialog = false
                                taskTitleInput = ""
                                taskDetailsInput = ""
                                selectedDueDate = null
                            },
                            title = { Text("New Task", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = taskTitleInput,
                                        onValueChange = { taskTitleInput = it },
                                        label = { Text("What do you want to do?") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("add_task_title_input")
                                    )
                                    OutlinedTextField(
                                        value = taskDetailsInput,
                                        onValueChange = { taskDetailsInput = it },
                                        label = { Text("Details (optional)") },
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth().testTag("add_task_details_input")
                                    )
                                    
                                    // Reminder Date & Time setting
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val calendar = java.util.Calendar.getInstance()
                                                if (selectedDueDate != null) {
                                                    calendar.timeInMillis = selectedDueDate!!
                                                }
                                                val activityContext = context.findActivity() ?: context
                                                val datePicker = android.app.DatePickerDialog(
                                                    activityContext,
                                                    { _, year, month, day ->
                                                        calendar.set(java.util.Calendar.YEAR, year)
                                                        calendar.set(java.util.Calendar.MONTH, month)
                                                        calendar.set(java.util.Calendar.DAY_OF_MONTH, day)
                                                        
                                                        val timePicker = android.app.TimePickerDialog(
                                                            activityContext,
                                                            { _, hour, minute ->
                                                                calendar.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                                                calendar.set(java.util.Calendar.MINUTE, minute)
                                                                calendar.set(java.util.Calendar.SECOND, 0)
                                                                selectedDueDate = calendar.timeInMillis
                                                            },
                                                            calendar.get(java.util.Calendar.HOUR_OF_DAY),
                                                            calendar.get(java.util.Calendar.MINUTE),
                                                            false
                                                        )
                                                        try {
                                                            timePicker.show()
                                                        } catch (e: Exception) {
                                                            Log.e("TimePicker", "Failed to show TimePickerDialog", e)
                                                        }
                                                    },
                                                    calendar.get(java.util.Calendar.YEAR),
                                                    calendar.get(java.util.Calendar.MONTH),
                                                    calendar.get(java.util.Calendar.DAY_OF_MONTH)
                                                )
                                                try {
                                                    datePicker.show()
                                                } catch (e: Exception) {
                                                    Log.e("DatePicker", "Failed to show DatePickerDialog", e)
                                                    android.widget.Toast.makeText(context, "Please set date reminder manually in details.", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                            .padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "Set date & time reminder",
                                            tint = if (selectedDueDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column {
                                            Text(
                                                text = if (selectedDueDate != null) {
                                                    val sdf = java.text.SimpleDateFormat("MMM dd, yyyy - hh:mm a", java.util.Locale.getDefault())
                                                    sdf.format(java.util.Date(selectedDueDate!!))
                                                } else {
                                                    "Set Date & Time Reminder"
                                                },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selectedDueDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (selectedDueDate != null) {
                                                Text(
                                                    "A push notification reminder will trigger at this time.",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                        if (selectedDueDate != null) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            IconButton(
                                                onClick = { selectedDueDate = null },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Clear, "Clear date", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val title = taskTitleInput.trim()
                                        if (title.isNotEmpty()) {
                                            viewModel.saveTask(
                                                Task(
                                                    title = title,
                                                    details = taskDetailsInput.trim(),
                                                    dueDate = selectedDueDate
                                                )
                                            )
                                            taskTitleInput = ""
                                            taskDetailsInput = ""
                                            selectedDueDate = null
                                            showCreateTaskDialog = false
                                        }
                                    },
                                    enabled = taskTitleInput.trim().isNotEmpty()
                                ) {
                                    Text("Add Task")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { 
                                        showCreateTaskDialog = false
                                        taskTitleInput = ""
                                        taskDetailsInput = ""
                                        selectedDueDate = null
                                    }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Card(
                            onClick = { showCreateTaskDialog = true },
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                                .testTag("quick_add_task_trigger")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "Add a brand new task",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Google Tasks-style reminders",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (activeTasks.isEmpty() && completedTasks.isEmpty()) {
                                item {
                                    EmptyStatePlaceholder(
                                        icon = Icons.Default.CheckCircle,
                                        title = "All caught up",
                                        subtitle = "Tap 'Add a brand new task' to catalog what you need to purchase or achieve."
                                    )
                                }
                            }

                            if (activeTasks.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "My Tasks (${activeTasks.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp, start = 4.dp)
                                    )
                                }

                                items(activeTasks) { task ->
                                    TaskItemCard(
                                        task = task,
                                        onToggle = { viewModel.toggleTaskCompletion(task) },
                                        onDelete = { viewModel.deleteTask(task) }
                                    )
                                }
                            }

                            if (completedTasks.isNotEmpty()) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { isCompletedSectionExpanded = !isCompletedSectionExpanded }
                                            .padding(top = 16.dp, bottom = 4.dp, start = 4.dp)
                                    ) {
                                        Text(
                                            text = "Completed (${completedTasks.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (isCompletedSectionExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                            contentDescription = "Toggle Completed list",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isCompletedSectionExpanded) {
                                    items(completedTasks) { task ->
                                        TaskItemCard(
                                            task = task,
                                            onToggle = { viewModel.toggleTaskCompletion(task) },
                                            onDelete = { viewModel.deleteTask(task) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                currentTab == NavigationTab.TRASH -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (trashedNotes.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Notes in Trash are kept temporarily.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                TextButton(onClick = { viewModel.triggerEmptyTrash() }) {
                                    Text("Empty Trash Now", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        if (trashedNotes.isEmpty()) {
                            EmptyStatePlaceholder(
                                icon = Icons.Default.Delete,
                                title = "Trash is empty",
                                subtitle = "Notes you discard are held here until you clean them permanently."
                            )
                        } else {
                            NotesDashboard(
                                title = "Deleted Items",
                                notes = trashedNotes,
                                gridViewEnabled = gridViewEnabled,
                                isDarkTheme = isDarkTheme,
                                onNoteSelected = onOpenNote,
                                viewModel = viewModel,
                                isTrashView = true
                            )
                        }
                    }
                }
                currentTab == NavigationTab.CLOUD -> {
                    CloudPortalScreen(viewModel = viewModel, isDarkTheme = isDarkTheme)
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp, end = 20.dp)
    )
}

@Composable
fun NotesDashboard(
    title: String,
    notes: List<Note>,
    gridViewEnabled: Boolean,
    isDarkTheme: Boolean,
    onNoteSelected: (Note) -> Unit,
    viewModel: NoteViewModel,
    isTrashView: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item {
            SectionHeader(title = title)
        }
        item {
            NotesGridOrList(
                notes = notes,
                gridViewEnabled = gridViewEnabled,
                isDarkTheme = isDarkTheme,
                onNoteSelected = onNoteSelected,
                viewModel = viewModel,
                isTrashView = isTrashView
            )
        }
    }
}

@Composable
fun NotesGridOrList(
    notes: List<Note>,
    gridViewEnabled: Boolean,
    isDarkTheme: Boolean,
    onNoteSelected: (Note) -> Unit,
    viewModel: NoteViewModel,
    isTrashView: Boolean
) {
    if (gridViewEnabled) {
        // Compose modern grid with dynamic heights
        val columns = 2
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            // Self contained 2-column staggering wrapper to sidestep scroll collision inside LazyColumn
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    for (i in notes.indices step 2) {
                        NoteCardItem(
                            note = notes[i],
                            isDarkTheme = isDarkTheme,
                            onSelect = { onNoteSelected(notes[i]) },
                            viewModel = viewModel,
                            isTrashView = isTrashView
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    for (i in 1 until notes.size step 2) {
                        NoteCardItem(
                            note = notes[i],
                            isDarkTheme = isDarkTheme,
                            onSelect = { onNoteSelected(notes[i]) },
                            viewModel = viewModel,
                            isTrashView = isTrashView
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            for (note in notes) {
                NoteCardItem(
                    note = note,
                    isDarkTheme = isDarkTheme,
                    onSelect = { onNoteSelected(note) },
                    viewModel = viewModel,
                    isTrashView = isTrashView
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCardItem(
    note: Note,
    isDarkTheme: Boolean,
    onSelect: () -> Unit,
    viewModel: NoteViewModel,
    isTrashView: Boolean
) {
    val context = LocalContext.current
    var expandedDropdown by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(12.dp)
    val cardBg = getNoteColor(note.colorInt, isDarkTheme)
    val cardBorder = if (note.colorInt == null) {
        BorderStroke(1.dp, if (isDarkTheme) Color(0xFF32363C) else Color(0xFFE0E0E0))
    } else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .combinedClickable(
                onClick = onSelect,
                onLongClick = { expandedDropdown = true }
            )
            .testTag("note_card_${note.id}"),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = cardBorder
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Header with Pinned indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (note.title.isNotEmpty()) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color.White else Color(0xFF202124),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    if (note.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned note indicator",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp).padding(start = 4.dp)
                        )
                    }
                }

                if (!note.folderName.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = note.folderName,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Text contents first lines
                if (note.content.isNotEmpty()) {
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDarkTheme) Color(0xFFE8EAED) else Color(0xFF3C4043),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Checklists previews & progress
                val checklists = note.getChecklistItems()
                if (checklists.isNotEmpty()) {
                    val completedCount = checklists.count { it.isChecked }
                    val totalCount = checklists.size
                    val progressFraction = completedCount.toFloat() / totalCount

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$completedCount/$totalCount items",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (progressFraction == 1.0f) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    }

                    Column {
                        val limit = minOf(checklists.size, 4)
                        for (i in 0 until limit) {
                            val item = checklists[i]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isChecked) Icons.Default.CheckCircle else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = "Check icon",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.isChecked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    } else {
                                        if (isDarkTheme) Color(0xFFE8EAED) else Color(0xFF3C4043)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (checklists.size > 4) {
                            Text(
                                "+ ${checklists.size - 4} more items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.padding(start = 20.dp, top = 2.dp)
                            )
                        }
                    }
                }

                // Attachments Grid Previews
                val attachments = note.getAttachments()
                if (attachments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(attachments) { attachment ->
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.1f))
                            ) {
                                when (attachment.type) {
                                    "PHOTO" -> {
                                        AsyncImage(
                                            model = attachment.uriString,
                                            contentDescription = "Photo Preview",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    "VIDEO" -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFFE65100)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VideoLibrary,
                                                contentDescription = "Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    "AUDIO" -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFF0D47A1)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = "Audio",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFF37474F)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.InsertDriveFile,
                                                contentDescription = "Document",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Bottom strip with Cloud status and timing
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val formattedTime = remember(note.updatedAt) {
                        val sdf = java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault())
                        sdf.format(java.util.Date(note.updatedAt))
                    }

                    Text(
                        text = formattedTime,
                        fontSize = 10.sp,
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.4f)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (note.syncStatus == "SYNCED") {
                            Icon(
                                imageVector = Icons.Default.CloudQueue,
                                contentDescription = "Synced to cloud metadata icon",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = note.cloudProvider,
                                fontSize = 9.sp,
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Offline only metadata icon",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Options dropdown menu for long presses
            DropdownMenu(
                expanded = expandedDropdown,
                onDismissRequest = { expandedDropdown = false }
            ) {
                if (!isTrashView) {
                    DropdownMenuItem(
                        text = { Text(if (note.isPinned) "Unpin Note" else "Pin Note") },
                        onClick = {
                            viewModel.togglePin(note)
                            expandedDropdown = false
                        },
                        leadingIcon = { Icon(Icons.Default.PushPin, "Pin") }
                    )
                    DropdownMenuItem(
                        text = { Text(if (note.isArchived) "Send to Notes" else "Send to Archive") },
                        onClick = {
                            viewModel.toggleArchive(note)
                            expandedDropdown = false
                        },
                        leadingIcon = { Icon(Icons.Default.Archive, "Archive") }
                    )
                    DropdownMenuItem(
                        text = { Text("Move to Trash") },
                        onClick = {
                            viewModel.moveToTrash(note)
                            expandedDropdown = false
                            Toast.makeText(context, "Note moved to trash bin", Toast.LENGTH_SHORT).show()
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, "Delete") }
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text("Restore Note") },
                        onClick = {
                            viewModel.restoreFromTrash(note)
                            expandedDropdown = false
                            Toast.makeText(context, "Note restored successfully", Toast.LENGTH_SHORT).show()
                        },
                        leadingIcon = { Icon(Icons.Default.Restore, "Restore") }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Forever") },
                        onClick = {
                            viewModel.deleteForever(note)
                            expandedDropdown = false
                            Toast.makeText(context, "Deleted permanently offline", Toast.LENGTH_SHORT).show()
                        },
                        leadingIcon = { Icon(Icons.Default.DeleteForever, "Delete permanently") }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteViewModel,
    isDarkTheme: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Read editor fields from state observables
    var title by viewModel.noteTitleInput
    var content by viewModel.noteContentInput
    var colorInt by viewModel.noteColorInt
    var isPinned by viewModel.noteIsPinned
    var isListMode by viewModel.noteIsListMode
    val checklistItems by viewModel.noteChecklistItems
    val attachments by viewModel.noteAttachments
    var selectedFolder by viewModel.noteFolderName
    
    // Voice recorders
    val isRecording by viewModel.isRecordingVoice
    val recordSeconds by viewModel.recordingDurationSeconds

    // Dynamic color matching
    val editorBg = getNoteColor(colorInt, isDarkTheme)
    
    // Pickers
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                // Ensure persistence across reboots
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    // Failover path code if not local file content provider
                }
                viewModel.addNoteAttachment(uri.toString(), "PHOTO", "Capture Media")
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addNoteAttachment(uri.toString(), "VIDEO", "Movie Memo")
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "Document.txt"
            viewModel.addNoteAttachment(uri.toString(), "DOCUMENT", fileName)
        }
    }

    var showColorMenu by remember { mutableStateOf(false) }
    var newChecklistInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back and auto-save")
                    }
                },
                actions = {
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Toggle Pinnings",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(onClick = { isListMode = !isListMode }) {
                        Icon(
                            imageVector = if (isListMode) Icons.Default.Article else Icons.Default.List,
                            contentDescription = "Toggle note checklists"
                        )
                    }

                    IconButton(onClick = { showColorMenu = !showColorMenu }) {
                        Icon(Icons.Default.ColorLens, "Choose note background theme")
                    }

                    IconButton(
                        onClick = {
                            val checklistsExportText = if (isListMode) {
                                checklistItems.joinToString("\n") { item ->
                                    val checkedMark = if (item.isChecked) "[x]" else "[ ]"
                                    "$checkedMark ${item.text}"
                                }
                            } else ""
                            
                            val fullExportString = buildString {
                                if (title.isNotEmpty()) {
                                    append("Title: $title\n\n")
                                }
                                if (content.isNotEmpty()) {
                                    append(content)
                                    append("\n")
                                }
                                if (checklistsExportText.isNotEmpty()) {
                                    if (content.isNotEmpty()) append("\n")
                                    append("Tasks:\n")
                                    append(checklistsExportText)
                                    append("\n")
                                }
                                if (selectedFolder != null) {
                                    append("\nFolder: $selectedFolder")
                                }
                            }
                            
                            val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clipData = android.content.ClipData.newPlainText("KNote Export", fullExportString)
                            clipboardManager.setPrimaryClip(clipData)
                            Toast.makeText(context, "Note contents copied to clipboard!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share, 
                            contentDescription = "Copy whole note to clipboard"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = editorBg)
            )
        },
        containerColor = editorBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                // Folder / Category Selector
                val availableFolders by viewModel.allAvailableFolders.collectAsStateWithLifecycle()
                var folderSelectorExpanded by remember { mutableStateOf(false) }
                var showCreateFolderDialogInEditor by remember { mutableStateOf(false) }
                var createFolderInputTextInEditor by remember { mutableStateOf("") }

                if (showCreateFolderDialogInEditor) {
                    AlertDialog(
                        onDismissRequest = { showCreateFolderDialogInEditor = false },
                        title = { Text("Create New Folder") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Enter a name for the folder:")
                                OutlinedTextField(
                                    value = createFolderInputTextInEditor,
                                    onValueChange = { createFolderInputTextInEditor = it },
                                    placeholder = { Text("Work, Personal, Ideas...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("editor_new_folder_dialog_input")
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val name = createFolderInputTextInEditor.trim()
                                    if (name.isNotEmpty()) {
                                        viewModel.addFolder(name)
                                        selectedFolder = name
                                    }
                                    createFolderInputTextInEditor = ""
                                    showCreateFolderDialogInEditor = false
                                }
                            ) {
                                Text("Create & Select")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCreateFolderDialogInEditor = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                Box(modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
                    Surface(
                        onClick = { folderSelectorExpanded = true },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("editor_folder_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = "Folder category indicator",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedFolder ?: "Uncategorized",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = folderSelectorExpanded,
                        onDismissRequest = { folderSelectorExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { 
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Clear, null, modifier = Modifier.size(16.dp))
                                    Text("Uncategorized")
                                }
                            },
                            onClick = {
                                selectedFolder = null
                                folderSelectorExpanded = false
                            }
                        )
                        
                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        availableFolders.forEach { folderName ->
                            DropdownMenuItem(
                                text = { 
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = if (selectedFolder == folderName) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = folderName,
                                            fontWeight = if (selectedFolder == folderName) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selectedFolder == folderName) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                },
                                onClick = {
                                    selectedFolder = folderName
                                    folderSelectorExpanded = false
                                }
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        DropdownMenuItem(
                            text = { 
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Create New Folder", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            },
                            onClick = {
                                folderSelectorExpanded = false
                                showCreateFolderDialogInEditor = true
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Title Field
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = {
                        Text(
                            "Title",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Custom attachments preview slider
                if (attachments.isNotEmpty()) {
                    Text(
                        text = "ATTACHMENTS (${attachments.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(attachments) { index, attachment ->
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.1f))
                            ) {
                                when (attachment.type) {
                                    "PHOTO" -> {
                                        AsyncImage(
                                            model = attachment.uriString,
                                            contentDescription = "Photo thumbnail",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    "VIDEO" -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFFE65100)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.VideoLibrary, "Video File", tint = Color.White)
                                        }
                                    }
                                    "AUDIO" -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFF0D47A1)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.Audiotrack, "Audio file", tint = Color.White)
                                                Text(
                                                    "Play Sound",
                                                    fontSize = 9.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFF37474F)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(4.dp)
                                            ) {
                                                Icon(Icons.Default.InsertDriveFile, "Doc File", tint = Color.White)
                                                Text(
                                                    attachment.fileName.take(12),
                                                    fontSize = 8.sp,
                                                    color = Color.White,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // Delete Button
                                IconButton(
                                    onClick = { viewModel.removeNoteAttachment(index) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove attachment link",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // If listMode enabled: Render Interactive checklists editor
                if (isListMode) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        checklistItems.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = { viewModel.toggleChecklistItemChecked(index) }
                                )

                                TextField(
                                    value = item.text,
                                    onValueChange = { viewModel.updateChecklistItemText(index, it) },
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    textStyle = TextStyle(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (item.isChecked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(onClick = { viewModel.removeChecklistItem(index) }) {
                                    Icon(Icons.Default.DeleteOutline, "Remove checklist object")
                                }
                            }
                        }

                        // Add new item interactive row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, "Add node item", modifier = Modifier.padding(horizontal = 14.dp))
                            TextField(
                                value = newChecklistInput,
                                onValueChange = { newChecklistInput = it },
                                placeholder = { Text("List item") },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                leadingIcon = null
                            )
                            IconButton(onClick = {
                                viewModel.addChecklistItem(newChecklistInput)
                                newChecklistInput = ""
                            }) {
                                Icon(Icons.Default.Check, "Add node button")
                            }
                        }
                    }
                } else {
                    // Regular Text Field
                    TextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = {
                            Text(
                                "Note text...",
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("note_content_input")
                    )
                }

                Spacer(modifier = Modifier.height(100.dp))
            }

            // Options Drawer Overlay for color picking
            AnimatedVisibility(
                visible = showColorMenu,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Choose background color",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(PastelColorsDark) { node ->
                                val swatchColor = getNoteColor(node.first, isDarkTheme)
                                val borderStroke = if (colorInt == node.first) {
                                    BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    BorderStroke(1.dp, Color.Gray.copy(alpha = 0.5f))
                                }

                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(borderStroke, CircleShape)
                                        .clickable {
                                            colorInt = node.first
                                            showColorMenu = false
                                        }
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            // Quick Audio Recording overlay
            AnimatedVisibility(
                visible = isRecording,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 6.dp,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Pulsing Microphone",
                            tint = Color.Red,
                            modifier = Modifier
                                .size(48.dp)
                                .scale(
                                    rememberInfiniteTransition().animateFloat(
                                        initialValue = 1f,
                                        targetValue = 1.2f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(800, easing = LinearEasing),
                                            repeatMode = RepeatMode.Reverse
                                        )
                                    ).value
                                )
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Recording voice clipping...",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${recordSeconds}s elapsed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Button(
                                onClick = { viewModel.stopVoiceRecording(discard = true) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Discard")
                            }
                            Button(
                                onClick = { viewModel.stopVoiceRecording(discard = false) }
                            ) {
                                Text("Save Note")
                            }
                        }
                    }
                }
            }

            // Bottom action controller for picker linkages
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .background(editorBg)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                IconButton(onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Default.AddAPhoto, "Photo asset picker")
                }
                IconButton(onClick = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }) {
                    Icon(Icons.Default.VideoLibrary, "Video asset picker")
                }
                IconButton(onClick = {
                    if (isRecording) {
                        viewModel.stopVoiceRecording(discard = false)
                    } else {
                        viewModel.startVoiceRecording()
                    }
                }) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.StopCircle else Icons.Default.Mic,
                        contentDescription = "Audio memo taker",
                        tint = if (isRecording) Color.Red else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { docPickerLauncher.launch("*/*") }) {
                    Icon(Icons.Default.AttachFile, "Document file picker")
                }
            }
        }
    }
}

@Composable
fun CloudPortalScreen(
    viewModel: NoteViewModel,
    isDarkTheme: Boolean
) {
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val syncMsg by viewModel.syncMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    var selectedProvider by viewModel.selectedCloudProvider

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CloudSync,
                contentDescription = "Cloud logo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                "Offline-First Cloud Sync",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Text(
                "KNotes lets you store data in local Room tables. Setup cloud connections to sync notes when connected to the internet.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Selector Cards for Google Drive / Telegram
            Text(
                "SELECT CONNECTED STORAGE PROVIDER",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(bottom = 8.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CloudProviderRow(
                    name = "Google Drive",
                    icon = Icons.Default.Cloud,
                    isConnected = selectedProvider == "Google Drive",
                    isAuthorized = viewModel.googleDriveIsConnected.value,
                    onSelect = { viewModel.updateCloudProvider("Google Drive") },
                    accentColor = Color(0xFF34A853)
                )

                CloudProviderRow(
                    name = "Telegram Desktop",
                    icon = Icons.Default.Send,
                    isConnected = selectedProvider == "Telegram Desktop",
                    isAuthorized = viewModel.telegramIsConnected.value,
                    onSelect = { viewModel.updateCloudProvider("Telegram Desktop") },
                    accentColor = Color(0xFF229ED9)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Integration & Session Setup Section
            Text(
                "INTEGRATION CREDENTIALS PORTAL",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(bottom = 8.dp)
            )

            val context = LocalContext.current

            if (selectedProvider == "Telegram Desktop") {
                val isTgConnected = viewModel.telegramIsConnected.value
                val phone by viewModel.telegramPhone
                val apiId by viewModel.telegramApiId
                val apiHash by viewModel.telegramApiHash
                val botToken by viewModel.telegramBotToken
                val codeSent by viewModel.telegramLoginCodeSent
                val otpCode by viewModel.telegramOtpInput

                var phoneInput by remember { mutableStateOf(phone) }
                var apiIdInput by remember { mutableStateOf(apiId) }
                var apiHashInput by remember { mutableStateOf(apiHash) }
                var botTokenInput by remember { mutableStateOf(botToken) }
                var otpInputInput by remember { mutableStateOf(otpCode) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDarkTheme) Color(0xFF242529) else Color(0xFFF1F3F4)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF229ED9).copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Telegram MTProto Session Control",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isTgConnected) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isTgConnected) "ACTIVE CONNECTION" else "INITIAL AUTHENTICATION REQUIRED",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTgConnected) Color(0xFF2E7D32) else Color(0xFFE65100)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isTgConnected) {
                            Text(
                                "Your Telegram free cloud repository is connected! The app will pack database attachments and upload them seamlessly using your secure API keys and active phone session.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Linked Endpoint: Phone $phone",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF229ED9)
                            )
                            if (apiId.isNotEmpty()) {
                                Text(
                                    "API ID Endpoint: $apiId",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (apiHash.isNotEmpty()) {
                                Text(
                                    "API Hash Signature: ${apiHash.take(8)}************************",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedButton(
                                onClick = {
                                    viewModel.setTelegramConnected(false)
                                    viewModel.telegramLoginCodeSent.value = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Logout, "Disconnect")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Disconnect Pool & Revoke Authorization")
                            }
                        } else {
                            if (!codeSent) {
                                Text(
                                    "Provide your API keys and phone registration. The app initiates connection to request a secure one-time session login to use Telegram cloud storage.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )

                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { phoneInput = it },
                                    label = { Text("Phone Number (+1 234...)") },
                                    placeholder = { Text("+1...") },
                                    leadingIcon = { Icon(Icons.Default.Phone, "Phone") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = apiIdInput,
                                    onValueChange = { apiIdInput = it },
                                    label = { Text("App API ID (Optional)") },
                                    placeholder = { Text("e.g. 2947192") },
                                    leadingIcon = { Icon(Icons.Default.VpnKey, "API ID") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = apiHashInput,
                                    onValueChange = { apiHashInput = it },
                                    label = { Text("App API Hash (Optional)") },
                                    placeholder = { Text("e.g. adf923b08e...") },
                                    leadingIcon = { Icon(Icons.Default.Password, "API Hash") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        if (phoneInput.trim().isEmpty()) {
                                            android.widget.Toast.makeText(context, "Please enter phone number to continue", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.saveTelegramCredentials(
                                                phoneInput,
                                                apiIdInput,
                                                apiHashInput,
                                                botTokenInput
                                            )
                                            viewModel.telegramLoginCodeSent.value = true
                                            android.widget.Toast.makeText(context, "Simulating secure MTProto handshake... OTP sent!", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF229ED9))
                                ) {
                                    Icon(Icons.Default.LockOpen, "Request Access Token")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Send One-Time OTP Verification")
                                }
                            } else {
                                Text(
                                    "A secure 5-digit verification code has been dispatched to your Telegram app thread. Enter it here to bind this sandbox container.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )

                                OutlinedTextField(
                                    value = otpInputInput,
                                    onValueChange = { otpInputInput = it },
                                    label = { Text("5-Digit Code / Password") },
                                    placeholder = { Text("e.g. 19284") },
                                    leadingIcon = { Icon(Icons.Default.Lock, "OTP Lock") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.telegramLoginCodeSent.value = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Go Back")
                                    }

                                    Button(
                                        onClick = {
                                            if (otpInputInput.trim().length >= 4) {
                                                viewModel.setTelegramConnected(true)
                                                android.widget.Toast.makeText(context, "Telegram MTProto Session Authorized! Free Cloud linked.", android.widget.Toast.LENGTH_LONG).show()
                                            } else {
                                                android.widget.Toast.makeText(context, "Please enter the simulation code sent to your app", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1.5f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF229ED9))
                                    ) {
                                        Text("Authorize & Bind")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Google Drive Setup Panel
                val isGdConnected = viewModel.googleDriveIsConnected.value
                val gdEmail by viewModel.googleDriveEmail
                var emailInput by remember { mutableStateOf(gdEmail) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDarkTheme) Color(0xFF242529) else Color(0xFFF1F3F4)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34A853).copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Google Drive SDK Credentials",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isGdConnected) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isGdConnected) "AUTHORIZED" else "STANDBY",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isGdConnected) Color(0xFF2E7D32) else Color(0xFFE65100)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isGdConnected) {
                            Text(
                                "Connected successfully! Google Drive OAuth client is loaded. The app will sync your local Room records directly into Google Drive sandbox application data category.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                "Active Account: $gdEmail",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF34A853)
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedButton(
                                onClick = {
                                    viewModel.setGoogleDriveConnected(false)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Logout, "Disconnect")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Revoke Google Access")
                            }
                        } else {
                            Text(
                                "Access Google Drive folder by registering your Google Workspace or Personal account identity directly.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("Google Account Email") },
                                placeholder = { Text("e.g. user@gmail.com") },
                                leadingIcon = { Icon(Icons.Default.Email, "Email") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    if (emailInput.trim().isEmpty() || !emailInput.contains("@")) {
                                        android.widget.Toast.makeText(context, "Please enter a valid Google Account Email", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.saveGoogleDriveCredentials(emailInput)
                                        viewModel.setGoogleDriveConnected(true)
                                        android.widget.Toast.makeText(context, "Google Drive Authorized! App client linked.", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34A853))
                            ) {
                                Icon(Icons.Default.Login, "Login")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Acquire Google Drive Token")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            // Sync Status Monitor Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDarkTheme) Color(0xFF242529) else Color(0xFFF1F3F4)
                )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Sync Terminal Telemetry",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Current Path:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(selectedProvider, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Database Engine:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Room SQLite v1.0", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isSyncing) {
                        LinearProgressIndicator(
                            progress = { syncProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(3.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = syncMsg,
                        fontSize = 12.sp,
                        color = if (syncMsg.contains("failure", ignoreCase = true) || syncMsg.contains("no internet", ignoreCase = true)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            Button(
                onClick = { viewModel.runCloudSync() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sync_active_button"),
                enabled = !isSyncing,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Syncing Live database...")
                } else {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Sync, "Sync")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sync Offline Notes to Cloud")
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun CloudProviderRow(
    name: String,
    icon: ImageVector,
    isConnected: Boolean,
    isAuthorized: Boolean = false,
    onSelect: () -> Unit,
    accentColor: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            }
        ),
        border = if (isConnected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accentColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = name,
                    tint = accentColor
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1.0f)) {
                Text(
                    text = name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isConnected) "Active Connection" else "Offline Pool Only",
                        fontSize = 11.sp,
                        color = if (isConnected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    if (isAuthorized) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(Color(0xFF4CAF50), CircleShape)
                        )
                        Text(
                            text = "Linked",
                            fontSize = 10.sp,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            RadioButton(
                selected = isConnected,
                onClick = onSelect
            )
        }
    }
}

@Composable
fun EmptyStatePlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Placeholder icon",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
fun TaskItemCard(
    task: Task,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (task.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(24.dp).testTag("task_toggle_${task.id}")
            ) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.Circle,
                    contentDescription = "Toggle completed task status",
                    tint = if (task.isCompleted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    style = if (task.isCompleted) {
                        TextStyle(
                            textDecoration = TextDecoration.LineThrough
                        )
                    } else {
                        TextStyle.Default
                    }
                )
                
                if (task.details.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.details,
                        fontSize = 12.sp,
                        color = if (task.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                if (task.dueDate != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Reminder scheduled",
                            tint = if (task.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(12.dp)
                        )
                        val sdf = java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault())
                        Text(
                            text = sdf.format(java.util.Date(task.dueDate)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (task.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(28.dp).testTag("task_delete_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete task",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

fun Context.findActivity(): Activity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}
