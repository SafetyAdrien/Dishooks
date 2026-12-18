@file:OptIn(ExperimentalLayoutApi::class)

package app.discoapphooks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.discoapphooks.*
import app.discoapphooks.ui.theme.Dc
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Small toggle chip (multiple choice among a few values). */
@Composable
private fun ToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val dc = Dc.c
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) dc.brand else dc.btnSecondary)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) { Text(label, color = if (selected) Color.White else dc.header, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

/** Strings of a JSON array field (`file_types`…). */
private fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: emptyList()

/**
 * Options of a menu, a radio group or checkboxes: one block per option,
 * fields full width. A radio group keeps a single option chosen by default.
 */
@Composable
fun ChoiceOptionsEditor(vm: AppViewModel, op: String, options: List<JsonObject>, max: Int, emoji: Boolean, single: Boolean = false, min: Int = 1) {
    val dc = Dc.c
    FieldLabel("Options · ${options.size}/$max")
    options.forEachIndexed { oi, o ->
        key(o.key) {
            val p = "$op/$oi"
            Column(
                Modifier.fillMaxWidth().clip(ComponentShape).border(1.dp, dc.border, ComponentShape).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Option ${oi + 1}", color = dc.headerSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconAction(Icons.Rounded.Close, "Retirer l'option", { vm.remove(p) }, size = 32.dp, enabled = options.size > min)
                }
                PathField(vm, "$p/label", o.str("label"), "Libellé", maxLength = 100)
                PathField(vm, "$p/value", o.str("value"), "Valeur", maxLength = 100)
                PathField(vm, "$p/description", o.str("description"), "Description", maxLength = 100, placeholder = "Facultatif")
                if (emoji) EmojiField(vm, "$p/emoji", o.child("emoji"))
                DSwitch(
                    "Sélectionnée par défaut", o.bool("default") == true,
                    { on ->
                        if (single && on) {
                            // a radio group: this one, and only this one
                            vm.setJson(op, JsonArray(options.mapIndexed { j, x -> if (j == oi) x.with("default" to jbool(true)) else x.without("default") }).toString())
                        } else vm.setBool("$p/default", on)
                    },
                )
            }
        }
    }
    if (options.size < max) {
        DButton("Ajouter une option", { vm.insertTemplate(op, "select_option") }, icon = Icons.Rounded.Add, kind = BtnKind.SECONDARY, small = true)
    }
}

/**
 * Users / roles / channels selected in advance (`default_values`): picked by
 * name with a connected bot, or by ID. A mentionable menu takes both kinds.
 */
@Composable
fun DefaultValuesEditor(vm: AppViewModel, p: String, s: JsonObject, type: Int?) {
    val guild = LocalGuild.current
    val defaults = s.arr("default_values")
    val kinds = when (type) {
        CT.USER_SELECT -> listOf("user")
        CT.ROLE_SELECT -> listOf("role")
        CT.MENTIONABLE_SELECT -> listOf("user", "role")
        else -> listOf("channel")
    }
    FieldLabel("Valeurs par défaut · ${defaults.size}")
    defaults.forEachIndexed { i, d ->
        key(d.key) {
            val dp = "$p/default_values/$i"
            val kind = d.str("type")?.takeIf { it in kinds } ?: kinds[0]
            Column(
                Modifier.fillMaxWidth().clip(ComponentShape).border(1.dp, Dc.c.border, ComponentShape).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (kinds.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                    Segmented(listOf("user" to "Membre", "role" to "Rôle"), kind, { vm.setText("$dp/type", it) }, Modifier.weight(1f))
                    IconAction(Icons.Rounded.Close, "Retirer", { vm.remove(dp) }, size = 32.dp)
                }
                val choices = guild?.let { g ->
                    when (kind) {
                        "user" -> g.members.map { it.id to it.displayName }
                        "role" -> g.roles.filter { it.name != "@everyone" }.map { it.id to "@${it.name}" }
                        else -> g.channels.filter { it.kind != 4u }.map { it.id to "#${it.name}" }
                    }
                }.orEmpty()
                if (choices.isNotEmpty()) DSelect(null, choices, d.str("id"), { vm.setText("$dp/id", it) }, placeholder = "Choisir…")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PathField(vm, "$dp/id", d.str("id"), null, Modifier.weight(1f), placeholder = "Identifiant (17 à 20 chiffres)", keyboardType = KeyboardType.Number)
                    if (kinds.size == 1) IconAction(Icons.Rounded.Close, "Retirer", { vm.remove(dp) }, size = 32.dp)
                }
            }
        }
    }
    DButton(
        "Ajouter une valeur par défaut", { vm.insertJson("$p/default_values", """{"id":"","type":"${kinds[0]}"}""") },
        icon = Icons.Rounded.Add, kind = BtnKind.SECONDARY, small = true,
    )
    if (guild == null) Hint("Connecte ton bot pour choisir par nom ; sinon colle l'identifiant (Discord › mode développeur › Copier l'identifiant).")
}

private val CHANNEL_TYPES = listOf(
    0 to "Texte", 5 to "Annonces", 2 to "Vocal", 13 to "Conférence", 15 to "Forum", 16 to "Média",
    4 to "Catégorie", 11 to "Fil public", 12 to "Fil privé", 10 to "Fil d'annonces",
)

/** Channel kinds a channel menu offers (`channel_types`); none chosen = all. */
@Composable
fun ChannelTypesPicker(vm: AppViewModel, p: String, s: JsonObject) {
    val chosen = (s["channel_types"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }.orEmpty().toSet()
    FieldLabel("Types de salons proposés")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((t, label) in CHANNEL_TYPES) {
            ToggleChip(label, t in chosen) {
                val next = if (t in chosen) chosen - t else chosen + t
                if (next.isEmpty()) vm.remove("$p/channel_types")
                else vm.setJson("$p/channel_types", JsonArray(CHANNEL_TYPES.map { it.first }.filter { it in next }.map { JsonPrimitive(it) }).toString())
            }
        }
    }
    Hint(if (chosen.isEmpty()) "Aucun choisi : tous les salons sont proposés." else "Seuls ces types de salons sont proposés.")
}

/** Kinds of files a modal upload accepts (`file_types`): image, video, audio, extensions. */
@Composable
fun FileTypesPicker(vm: AppViewModel, p: String, c: JsonObject) {
    val types = c.strings("file_types")
    val kinds = listOf("image" to "Images", "video" to "Vidéos", "audio" to "Audio")
    val exts = types.filter { it.startsWith(".") }
    fun write(kindsOn: List<String>, extensions: List<String>) {
        val all = kindsOn + extensions
        if (all.isEmpty()) vm.remove("$p/file_types") else vm.setJson("$p/file_types", JsonArray(all.map { JsonPrimitive(it) }).toString())
    }
    FieldLabel("Fichiers acceptés")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((k, label) in kinds) {
            ToggleChip(label, k in types) {
                val on = types.filter { it in kinds.map { x -> x.first } }
                write(if (k in on) on - k else on + k, exts)
            }
        }
    }
    var draft by remember(p) { mutableStateOf(exts.joinToString(", ")) }
    DField(
        draft,
        { t ->
            draft = t
            val parsed = t.split(Regex("[,\\s]+")).filter { it.isNotBlank() }.map { if (it.startsWith(".")) it else ".$it" }.distinct()
            write(types.filter { !it.startsWith(".") }, parsed)
        },
        "Extensions", placeholder = ".pdf, .zip",
    )
    Hint(if (types.isEmpty()) "Rien de coché : tous les fichiers sont acceptés." else "Discord vérifie l'extension du fichier.")
}
