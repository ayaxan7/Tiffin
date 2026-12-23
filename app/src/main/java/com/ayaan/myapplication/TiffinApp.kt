package com.ayaan.myapplication

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.ayaan.myapplication.data.*
import com.ayaan.myapplication.ui.theme.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun dateLabel(timestamp: Long): String = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a z", Locale.ENGLISH))

@Composable fun TiffinApp(vm: TiffinViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Keep NavHost composed behind initialization/paywall so restored entries are never discarded.
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val id = entry?.arguments?.getString("id")
    val visible = when {
        !state.initialized -> null
        state.paywall != null -> "paywall/${state.paywall}"
        route == "detail/{id}" && state.kitchens is KitchenState.Success -> "detail/$id"
        route == "kitchens" && state.kitchens is KitchenState.Success -> "kitchens"
        else -> null
    }
    LaunchedEffect(visible) { visible?.let(vm::viewed) }
    Surface(color = Ink, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            NavHost(navController = nav, startDestination = "kitchens") {
                composable("kitchens") { backStack ->
                    KitchenList(state, vm::reloadKitchens) { kitchen ->
                        if (state.initialized && state.paywall == null &&
                            backStack.lifecycle.currentState == Lifecycle.State.RESUMED &&
                            nav.currentDestination?.route == "kitchens") {
                            nav.navigate("detail/${kitchen.id}") { launchSingleTop = true }
                        }
                    }
                }
                composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { detail ->
                    val kitchenId = detail.arguments?.getString("id")
                    KitchenDetail(state, kitchenId, vm::reloadKitchens,
                        { if (nav.currentDestination?.route == "detail/{id}") nav.popBackStack() }, vm::subscribe)
                }
            }
            if (!state.initialized) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    StatusPanel(if (state.storageError == null) "Getting your table ready…" else "Your membership is safe",
                        state.storageError, if (state.storageError != null) vm::initialize else null)
                }
            } else if (state.paywall != null) {
                BackHandler(enabled = true) { if (!state.busy) vm.dismissPaywall() }
                Paywall(state, vm::purchase, vm::dismissPaywall)
            }
        }
    }
}

@Composable private fun KitchenList(state: AppState, retry: () -> Unit, open: (Kitchen) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("All") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("tiffin.", style = MaterialTheme.typography.headlineMedium, color = Lime)
                Tag(if (state.membership.paid) "MEMBER" else "MADE AT HOME")
            }
            Spacer(Modifier.height(30.dp))
            Text("A little closer\nto home.", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(12.dp))
            Text("Daily meals from neighbourhood kitchens.\nFreshly cooked. Full of care.", color = Muted)
            Spacer(Modifier.height(24.dp))
            Text("BENGALURU  /  YOUR NEIGHBOURHOOD", style = MaterialTheme.typography.labelSmall, color = Lime)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("All", "Veg", "Non-veg").forEach { label ->
                    FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Lime, selectedLabelColor = Ink))
                }
            }
        }
        when (val result = state.kitchens) {
            KitchenState.Loading -> item { StatusPanel("Finding something delicious…") }
            KitchenState.Empty -> item { StatusPanel("The kitchens are quiet", "No kitchens are available right now. Check back soon.", retry) }
            is KitchenState.Error -> item { StatusPanel("Couldn’t load kitchens", result.message, retry) }
            is KitchenState.Success -> {
                val shown = result.kitchens.filter { filter == "All" || it.vegetarian == (filter == "Veg") }
                item { Text("${shown.size} home kitchens", style = MaterialTheme.typography.titleMedium) }
                if (shown.isEmpty()) item { StatusPanel("No kitchens in this category", "Try another food preference.", { filter = "All" }, "Show all kitchens") }
                items(shown, key = { it.id }) { kitchen -> KitchenCard(kitchen) { open(kitchen) } }
                item { Text("Good food. Familiar flavours. Every day.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp)) }
            }
        }
    }
}

@Composable private fun KitchenCard(kitchen: Kitchen, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Border)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MealArt(Modifier.size(72.dp), kitchen.vegetarian)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(kitchen.name, style = MaterialTheme.typography.titleMedium)
                Text(kitchen.cuisine, color = Muted, style = MaterialTheme.typography.bodyMedium)
                Text(kitchen.neighbourhood, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        HorizontalDivider(color = Border, modifier = Modifier.padding(horizontal = 18.dp))
        Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("₹${kitchen.price} / tiffin", fontWeight = FontWeight.Bold); Text(if (kitchen.vegetarian) "● Vegetarian" else "● Non-vegetarian", color = if (kitchen.vegetarian) Lime else Color(0xFFFFC18A), style = MaterialTheme.typography.bodySmall) }
            Text("★ ${kitchen.rating}  ›", color = Lime, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { contentDescription = "Rated ${kitchen.rating} out of 5. View kitchen" })
        }
    }
}

@Composable private fun KitchenDetail(state: AppState, id: String?, retry: () -> Unit, back: () -> Unit, subscribe: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = back, modifier = Modifier.padding(start = 12.dp, top = 4.dp)) { Text("‹  All kitchens") }
        when (val result = state.kitchens) {
            KitchenState.Loading -> StatusPanel("Preparing the menu…")
            is KitchenState.Error -> StatusPanel("Couldn’t load this kitchen", result.message, retry)
            KitchenState.Empty -> StatusPanel("Kitchen unavailable", "Our menu is currently empty.", retry)
            is KitchenState.Success -> {
                val kitchen = result.kitchens.find { it.id == id }
                if (kitchen == null) { StatusPanel("Kitchen unavailable", "This kitchen is no longer in our local menu.", back, "Browse kitchens"); return }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    item {
                        Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(24.dp)).background(Panel), contentAlignment = Alignment.Center) {
                            MealArt(Modifier.size(140.dp), kitchen.vegetarian)
                            Text("HOME COOKED", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
                        }
                    }
                    item {
                        Tag(if (kitchen.vegetarian) "VEGETARIAN" else "NON-VEGETARIAN")
                        Spacer(Modifier.height(12.dp))
                        Text(kitchen.name, style = MaterialTheme.typography.headlineLarge)
                        Text("${kitchen.cuisine}  ·  ${kitchen.neighbourhood}", color = Muted, modifier = Modifier.padding(top = 8.dp))
                        Text("★ ${kitchen.rating} / 5  ·  Made fresh daily", color = Lime, modifier = Modifier.padding(top = 12.dp))
                        Text(kitchen.description, color = Muted, modifier = Modifier.padding(top = 16.dp))
                    }
                    item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("This week’s menu", style = MaterialTheme.typography.titleLarge); Text("7 DAYS", color = Lime, style = MaterialTheme.typography.labelSmall) } }
                    items(kitchen.menu, key = { it.day }) { day ->
                        Column { Text(day.day.uppercase(), color = Lime, style = MaterialTheme.typography.labelSmall); Text(day.meal, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)); HorizontalDivider(color = Border) }
                    }
                    if (state.membership.paid) item { Text("Membership active\nNext renewal: ${dateLabel(state.membership.renewalAt)}\n₹249/month · simulation only", color = Lime) }
                }
                Surface(color = Panel, shadowElevation = 0.dp) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("₹${kitchen.price} / tiffin", style = MaterialTheme.typography.titleMedium)
                            Text(if (state.membership.paid) "YOU’RE A MEMBER" else "TIFFIN MEMBERSHIP", color = Lime, style = MaterialTheme.typography.labelSmall)
                        }
                        if (state.membership.paid) {
                            Tag("✓  Subscribed · membership active")
                        } else PrimaryButton("Subscribe", onClick = subscribe)
                        Text("Meal prices are separate from membership. Demo only.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable private fun Paywall(state: AppState, purchase: () -> Unit, dismiss: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Ink) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("tiffin. plus", color = Lime, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = dismiss, enabled = !state.busy) { Text("Not now", color = Muted) }
            }
            MealArt(Modifier.size(110.dp).align(Alignment.CenterHorizontally), true)
            Text("Your everyday.\nA little better.", style = MaterialTheme.typography.headlineLarge)
            Text("One membership. A neighbourhood of home kitchens.", color = Muted, style = MaterialTheme.typography.bodyLarge)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("✓  Discover your daily favourites", color = White)
                Text("✓  Explore seven days of home-style meals", color = White)
                Text("✓  Membership across all 12 kitchens", color = White)
            }
            Surface(color = Panel, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Border)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Tag("SIMPLE, UPFRONT PRICING")
                    Text("₹1 now", style = MaterialTheme.typography.headlineLarge, color = Lime)
                    Text("₹1 will be charged immediately.", fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = Border)
                    Text("24 hours later", color = Muted, style = MaterialTheme.typography.labelLarge)
                    Text("₹249 charged automatically", style = MaterialTheme.typography.titleMedium)
                    Text(dateLabel(MembershipRules.firstRenewal(state.quoteAt)), color = Lime)
                    Text("Then ₹249/month, automatically.\nMeal prices are additional.", color = Muted)
                }
            }
            Text("The date above is calculated from when this offer opened. Your exact renewal is set to 24 hours after purchase and shown on the kitchen screen.", color = Muted, style = MaterialTheme.typography.bodySmall)
            state.actionError?.let { Text(it, color = Danger) }
            PrimaryButton(if (state.busy) "Saving membership…" else "Simulate purchase · ₹1", enabled = !state.busy, onClick = purchase)
            Text("SIMULATION ONLY · No money is charged.\nNo payment details needed. No real recurring payments.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun PrimaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Ink)) { Text(label, style = MaterialTheme.typography.labelLarge) }
}
@Composable private fun Tag(label: String) {
    Surface(color = Lime.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
        Text(label, color = Lime, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
    }
}
@Composable private fun StatusPanel(title: String, message: String? = null, retry: (() -> Unit)? = null, retryLabel: String = "Try again") {
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (message == null) CircularProgressIndicator(color = Lime, modifier = Modifier.size(28.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        message?.let { Text(it, color = Muted) }
        retry?.let { OutlinedButton(onClick = it) { Text(retryLabel) } }
    }
}

// Local vector-style thali illustration; no image requests or network permission.
@Composable private fun MealArt(modifier: Modifier, veg: Boolean) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Color(0xFF243021), r, c)
        drawCircle(Color(0xFF56634D), r * .86f, c)
        drawCircle(Color(0xFFCFBE91), r * .78f, c)
        drawCircle(Color(0xFFEBD8A7), r * .37f, Offset(c.x + r * .25f, c.y + r * .26f))
        drawCircle(Color(0xFFD7B66D), r * .30f, Offset(c.x + r * .22f, c.y + r * .29f))
        drawCircle(Color(0xFF493F26), r * .29f, Offset(c.x - r * .35f, c.y - r * .27f))
        drawCircle(Color(0xFFD8A53B), r * .23f, Offset(c.x - r * .35f, c.y - r * .27f))
        drawCircle(Color(0xFF36482B), r * .27f, Offset(c.x + r * .28f, c.y - r * .34f))
        drawCircle(if (veg) Lime.copy(alpha = .65f) else Color(0xFFC57346), r * .21f, Offset(c.x + r * .28f, c.y - r * .34f))
        drawCircle(Color(0xFF6C913C), r * .17f, Offset(c.x - r * .39f, c.y + r * .32f))
        drawCircle(Color(0xFFE1EDAD), r * .10f, Offset(c.x - r * .39f, c.y + r * .32f))
    }
}
