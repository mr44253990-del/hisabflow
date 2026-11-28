package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.ui.navigation.Routes

/** One entry in the global hamburger menu. */
data class GlobalMenuItem(
    val label: String,
    val icon: ImageVector,
    val route: String
)

/**
 * Global menu destinations, in display order. Home is first so deep
 * screens (which have no bottom bar) always have a way back. Categories
 * has no screen yet and routes to ComingSoonScreen like the other
 * unbuilt routes.
 */
val GLOBAL_MENU_ITEMS: List<GlobalMenuItem> = listOf(
    GlobalMenuItem("Home", Icons.Filled.Home, Routes.HOME),
    GlobalMenuItem("Settings", Icons.Filled.Settings, Routes.SETTINGS),
    GlobalMenuItem("Accounts", Icons.Filled.AccountBalanceWallet, Routes.ACCOUNTS),
    GlobalMenuItem("Categories", Icons.Filled.Category, Routes.CATEGORIES),
    GlobalMenuItem("Budgets", Icons.Filled.Savings, Routes.BUDGETS),
    GlobalMenuItem("Goals", Icons.Filled.Flag, Routes.GOALS),
    GlobalMenuItem("Loans", Icons.Filled.CreditCard, Routes.LOANS),
    GlobalMenuItem("Reminders", Icons.Filled.Notifications, Routes.REMINDERS),
    GlobalMenuItem("Backup", Icons.Filled.Backup, Routes.BACKUP),
    GlobalMenuItem("Export", Icons.Filled.Share, Routes.EXPORT),
    GlobalMenuItem("Security", Icons.Filled.Lock, Routes.SECURITY),
    GlobalMenuItem("AI Assistant", Icons.Filled.SmartToy, Routes.AI_ASSISTANT),
    GlobalMenuItem("About", Icons.Filled.Info, Routes.ABOUT)
)

/**
 * The single app top bar, rendered by the NavHost Scaffold on every screen
 * except Splash / Welcome / Permission / InitialSetup / Lock: a menu button
 * (plus a back button on screens that have no back button of their own)
 * with the HisabFlow brand. Screens must not add their own TopAppBar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisabFlowTopBar(
    showBack: Boolean,
    onBack: () -> Unit,
    onMenuClick: () -> Unit
) {
    TopAppBar(
        title = {
            Text("HisabFlow", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        },
        navigationIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBack) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                IconButton(onClick = onMenuClick) {
                    Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}

/**
 * Global navigation drawer content: user name + total balance header, then
 * one row per destination. Rendered once by the NavHost's
 * ModalNavigationDrawer, so Settings is reachable from every page in two
 * taps (menu button, then Settings).
 */
@Composable
fun GlobalMenuDrawer(
    userName: String,
    totalBalanceText: String,
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    ) {
        // Header: brand gradient, initial avatar, name + total balance.
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1E5BFF), Color(0xFF7B2FFF), Color(0xFFFF2E9A))
                    )
                )
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column {
                Box(
                    Modifier
                        .size(56.dp)
                        .background(Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = userName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Total balance",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.75f)
                )
                Text(
                    text = totalBalanceText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        GLOBAL_MENU_ITEMS.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label, fontSize = 15.sp) },
                icon = { Icon(item.icon, contentDescription = null) },
                selected = currentRoute == item.route,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}
