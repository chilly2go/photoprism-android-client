package ua.com.radiokot.photoprism.features.people.view

import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.DialogNameFaceBinding

/**
 * Suggests known people while a name is typed in [DialogNameFaceBinding],
 * as chips inside the dialog rather than a dropdown popup, which used to vanish
 * once a single name was left. Also says whether the typed name assigns
 * an existing person or creates a new one.
 */
class NameSuggestionsView(
    private val binding: DialogNameFaceBinding,
    knownNames: List<String>,
    private val initialName: String?,
) {
    private val knownNames = knownNames.filter(String::isNotBlank).distinct()
    private val otherNames = this.knownNames.filter { it != initialName }

    init {
        binding.nameEditText.doAfterTextChanged { update() }
    }

    private val typedName: String
        get() = binding.nameEditText.text?.toString()?.trim().orEmpty()

    /**
     * The known name the typed one means, ignoring case and surrounding spaces,
     * so a typed "lea " still assigns the existing "Lea" instead of creating a new person.
     */
    private fun matchingKnownName(typed: String): String? =
        knownNames.firstOrNull { it.equals(typed, ignoreCase = true) }

    /**
     * The name to submit: the existing spelling if the typed name means a known person.
     */
    val resultName: String
        get() = typedName.let { matchingKnownName(it) ?: it }

    fun update() {
        val context = binding.root.context
        val typed = typedName
        val match = matchingKnownName(typed)

        val shownNames =
            if (typed.isEmpty() || match != null)
                emptyList()
            else
                otherNames
                    .filter { name ->
                        name.split(' ', '-').any { it.startsWith(typed, ignoreCase = true) }
                    }
                    .plus(otherNames.filter { it.contains(typed, ignoreCase = true) })
                    .distinct()
                    .take(MAX_SHOWN)

        binding.suggestionsChipGroup.removeAllViews()
        shownNames.forEach { name ->
            binding.suggestionsChipGroup.addView(
                Chip(context).apply {
                    text = name
                    setChipIconResource(R.drawable.ic_account)
                    isChipIconVisible = true
                    setOnClickListener {
                        binding.nameEditText.setText(name)
                        binding.nameEditText.setSelection(name.length)
                    }
                }
            )
        }
        binding.suggestionsChipGroup.isVisible = shownNames.isNotEmpty()

        binding.nameTextInput.helperText =
            when {
                typed.isEmpty() || typed == initialName ->
                    null

                match != null ->
                    context.getString(R.string.people_overview_name_existing_person, match)

                else ->
                    context.getString(R.string.people_overview_name_new_person)
            }
    }

    private companion object {
        private const val MAX_SHOWN = 6
    }
}

/**
 * The default 80dp above and below the dialog leave too little room
 * for the name suggestions once the keyboard is shown.
 */
fun MaterialAlertDialogBuilder.withSmallVerticalInsets(): MaterialAlertDialogBuilder = apply {
    val inset = (16 * context.resources.displayMetrics.density).toInt()
    setBackgroundInsetTop(inset)
    setBackgroundInsetBottom(inset)
}
