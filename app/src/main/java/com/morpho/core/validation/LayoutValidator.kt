package com.morpho.core.validation

import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.LayoutParser

object LayoutValidator {
    data class ValidationResult(
        val isValid: Boolean,
        val errors: List<ValidationError> = emptyList(),
        val warnings: List<ValidationWarning> = emptyList()
    )

    data class ValidationError(
        val message: String,
        val nodeId: String? = null,
        val severity: Severity = Severity.ERROR
    )

    data class ValidationWarning(
        val message: String,
        val nodeId: String? = null
    )

    enum class Severity { ERROR, WARNING, INFO }

    fun validate(layout: LayoutNode): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        val warnings = mutableListOf<ValidationWarning>()

        validateNode(layout, errors, warnings)

        return ValidationResult(
            isValid = errors.none { it.severity == Severity.ERROR },
            errors = errors,
            warnings = warnings
        )
    }

    private fun validateNode(
        node: LayoutNode,
        errors: MutableList<ValidationError>,
        warnings: MutableList<ValidationWarning>
    ) {
        // Check type
        if (node.type.isEmpty()) {
            errors.add(ValidationError("Empty type", node.id))
        }

        // Check ID format
        node.id?.let { id ->
            if (id.contains(" ")) {
                warnings.add(ValidationWarning("ID contains spaces: '$id'", id))
            }
            if (id.startsWith("_")) {
                warnings.add(ValidationWarning("ID starts with underscore: '$id'", id))
            }
        }

        // Check attributes
        node.attributes?.forEach { (key, value) ->
            if (key.isEmpty()) {
                errors.add(ValidationError("Empty attribute key", node.id))
            }
            if (key.contains("  ")) {
                warnings.add(ValidationWarning("Attribute key has double spaces: '$key'", node.id))
            }
        }

        // Check recursive
        node.children?.forEach { child ->
            validateNode(child, errors, warnings)
        }
    }

    fun validateViewHierarchy(view: View): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        val warnings = mutableListOf<ValidationWarning>()

        validateView(view, errors, warnings)

        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings
        )
    }

    private fun validateView(
        view: View,
        errors: MutableList<ValidationError>,
        warnings: MutableList<ValidationWarning>
    ) {
        val id = if (view.id != View.NO_ID) view.resources.getResourceEntryName(view.id) else null

        // Check for missing IDs in interactive views
        if (view.isClickable && id == null) {
            warnings.add(ValidationWarning("Clickable view without ID", null))
        }

        // Check for duplicate IDs
        // (would need global tracking for full check)

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                validateView(view.getChildAt(i), errors, warnings)
            }
        }
    }
}

object MorphoValidator {
    private var isEnabled = false

    fun enable() { isEnabled = true }
    fun disable() { isEnabled = false }

    fun validateOrThrow(layout: LayoutNode) {
        if (!isEnabled) return
        
        val result = LayoutValidator.validate(layout)
        if (!result.isValid) {
            val msg = result.errors.joinToString(", ") { it.message }
            throw IllegalStateException("Layout validation failed: $msg")
        }
    }
}