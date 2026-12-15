package app.vouch.feature

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vouch.data.Category
import app.vouch.data.DemoStore
import app.vouch.data.ProofKind
import app.vouch.data.ProofWindow
import app.vouch.feature.pose.Exercise
import app.vouch.ui.CategoryScene
import app.vouch.ui.Display
import app.vouch.ui.PrimaryButton
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import kotlinx.coroutines.launch
import java.time.LocalTime

private enum class When(val label: String, val window: ProofWindow?) {
    Morning("Morning · 6–10 am", ProofWindow(LocalTime.of(6, 0), LocalTime.of(10, 0))),
    Afternoon("Afternoon · 12–4 pm", ProofWindow(LocalTime.of(12, 0), LocalTime.of(16, 0))),
    Evening("Evening · 6–10 pm", ProofWindow(LocalTime.of(18, 0), LocalTime.of(22, 0))),
    Anytime("Any time", null),
}

private val suggestions = mapOf(
    Category.Gym to "5 push-ups",
    Category.Run to "Run 3 km",
    Category.Walk to "Walk after dinner",
    Category.Read to "Read 20 pages",
    Category.Meal to "Home-cooked dinner",
    Category.Mind to "10 minutes of quiet",
    Category.Other to "",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewPromiseSheet(store: DemoStore, onDismiss: () -> Unit) {
    val c = oceanColors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(Category.Gym) }
    var title by remember { mutableStateOf("") }
    var countReps by remember { mutableStateOf(true) }
    var target by remember { mutableIntStateOf(5) }
    var exercise by remember { mutableStateOf(Exercise.Pushup) }
    var whenPick by remember { mutableStateOf(When.Anytime) }
    val shownTitle = title.ifBlank { suggestions[category].orEmpty().ifBlank { "Your promise" } }
    val repsAllowed = category == Category.Gym

    fun close() = scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = c.base,
        dragHandle = { Box(Modifier.padding(top = 10.dp).size(40.dp, 5.dp).clip(CircleShape).background(c.line)) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("New promise", style = MaterialTheme.typography.headlineSmall, color = c.ink, modifier = Modifier.padding(top = 8.dp))

            // Live preview of the card it will become.
            Column(Modifier.fillMaxWidth().glass(c, RoundedCornerShape(24.dp), 10.dp)) {
                Box(Modifier.fillMaxWidth().height(96.dp)) {
                    CategoryScene(category, Modifier.fillMaxSize())
                    Text(category.emoji, fontSize = 26.sp, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp))
                }
                Column(Modifier.padding(16.dp)) {
                    Text(shownTitle, fontFamily = Display, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = if (title.isBlank()) c.inkSoft else c.ink)
                    Text(
                        "${whenPick.label} · " + if (repsAllowed && countReps) "$target ${exercise.label}, counted live" else "photo, checked on-device",
                        fontSize = 13.sp, color = c.inkSoft,
                    )
                }
            }

            Label("What kind")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { cat ->
                    Chip("${cat.emoji}  ${cat.label}", selected = cat == category) { category = cat }
                }
            }

            Label("The promise")
            BasicTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it },
                singleLine = true,
                textStyle = TextStyle(color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().glass(c, RoundedCornerShape(18.dp), 4.dp).padding(16.dp),
                decorationBox = { inner ->
                    if (title.isEmpty()) Text(suggestions[category].orEmpty().ifBlank { "Something small and specific" }, color = c.inkSoft, fontSize = 17.sp)
                    inner()
                },
            )

            AnimatedVisibility(repsAllowed, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Label("Proof")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Count reps live", selected = countReps, modifier = Modifier.weight(1f)) { countReps = true }
                        Chip("Photo", selected = !countReps, modifier = Modifier.weight(1f)) { countReps = false }
                    }
                    AnimatedVisibility(countReps) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Exercise.entries.forEach { e ->
                                    Chip(e.label.replaceFirstChar { it.uppercase() }, selected = exercise == e, modifier = Modifier.weight(1f)) { exercise = e }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 20, 30).forEach { n -> Chip("$n", selected = target == n, modifier = Modifier.weight(1f)) { target = n } }
                            }
                        }
                    }
                }
            }

            Label("When")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                When.entries.forEach { w -> Chip(w.label, selected = w == whenPick) { whenPick = w } }
            }

            Spacer(Modifier.height(4.dp))
            PrimaryButton("Make the promise", Modifier.fillMaxWidth(), icon = Icons.Rounded.Check) {
                store.addGoal(
                    title = title.ifBlank { suggestions[category].orEmpty().ifBlank { category.label } }.trim(),
                    category = category,
                    window = whenPick.window,
                    proof = if (repsAllowed && countReps) ProofKind.Reps(target, exercise) else ProofKind.Photo,
                )
                close()
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = oceanColors.inkSoft, modifier = Modifier.padding(bottom = 0.dp))
}

@Composable
private fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = oceanColors
    val bg by animateColorAsState(if (selected) c.accent else c.surface.copy(alpha = 0.7f), label = "chip")
    val fg by animateColorAsState(if (selected) c.onAccent else c.ink, label = "chipText")
    Box(
        modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected) c.accent else c.line, CircleShape)
            .pressable(onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
