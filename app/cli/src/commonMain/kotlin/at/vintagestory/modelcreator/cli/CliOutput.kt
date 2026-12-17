package at.vintagestory.modelcreator.cli

import at.vintagestory.modelcreator.interop.AnimationChange
import at.vintagestory.modelcreator.interop.DiffFieldChange
import at.vintagestory.modelcreator.interop.ElementChange
import at.vintagestory.modelcreator.interop.ModelDiffResult
import at.vintagestory.modelcreator.interop.TextureChange
import at.vintagestory.modelcreator.interop.TextureSizeChange

/**
 * Prints the supplied Java-compatible options so none of them is silently ignored.
 *
 * The `-t` path changes resolved texture file paths during ingest, while `-s` has no headless shape
 * loader in this module, so the shape path is reported explicitly for the operator.
 *
 * @param CliOptions options The parsed CLI options.
 * @param Function out Receives one output line at a time.
 */
internal fun emitOptionContext(options: CliOptions, out: (String) -> Unit) {
	val texturePath = options.texturePath

	if (texturePath != null) {
		out("texture path: $texturePath")
	}

	val shapePath = options.shapePath

	if (shapePath != null) {
		out("shape path: $shapePath")
		out("shape note: shape files are not loaded by the diagnostic CLI.")
	}
}

/**
 * Prints warnings, unresolved animation names, and ignored keys in sorted deterministic order.
 *
 * @param List<String> warnings The warnings collected while reading and converting.
 * @param Set<String> unresolvedAnimationElements The animated names absent from the tree.
 * @param List<String> ignoredKeys The unknown JSON keys skipped by the codec.
 * @param Function out Receives one output line at a time.
 */
internal fun emitDiagnostics(
	warnings: List<String>,
	unresolvedAnimationElements: Set<String>,
	ignoredKeys: List<String>,
	out: (String) -> Unit,
) {
	out("warnings: ${warnings.size}")

	for (warning in warnings) {
		for (warningLine in warning.split('\n')) {
			if (warningLine.isNotEmpty()) {
				out("  $warningLine")
			}
		}
	}

	val unresolved = unresolvedAnimationElements.sorted()
	out("unresolved animation elements: ${unresolved.size}")

	for (name in unresolved) {
		out("  $name")
	}

	val sortedIgnoredKeys = ignoredKeys.sorted()
	out("ignored keys: ${sortedIgnoredKeys.size}")

	for (key in sortedIgnoredKeys) {
		out("  $key")
	}
}

/**
 * Prints the texture table with each code's path, file path, model size, and missing state.
 *
 * @param List<CliTextureRow> rows The sorted texture rows to print.
 * @param Function out Receives one output line at a time.
 */
internal fun emitTextureTable(rows: List<CliTextureRow>, out: (String) -> Unit) {
	out("texture table:")

	if (rows.isEmpty()) {
		out("  (none)")

		return
	}

	for (row in rows) {
		out("  ${row.code}:")
		out("    path: ${row.path ?: "(none)"}")
		out("    file: ${row.filePath ?: "(none)"}")
		out("    size: ${row.size.width}x${row.size.height} ${sizeSourceLabel(row.hasSizeOverride)}")
		out("    missing: ${yesNo(row.missing)}")
	}
}

/**
 * Prints the texture table with PNG dimension checks from TextureReconcile.validateTextureSize.
 *
 * @param List<CliTextureRow> rows The sorted texture rows to print.
 * @param Function readFile Reads texture file bytes, or returns null when unavailable.
 * @param Function out Receives one output line at a time.
 */
internal fun emitTextureCheckTable(
	rows: List<CliTextureRow>,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
) {
	out("texture table:")

	if (rows.isEmpty()) {
		out("  (none)")

		return
	}

	for (row in rows) {
		out("  ${row.code}:")
		out("    path: ${row.path ?: "(none)"}")
		out("    file: ${row.filePath ?: "(none)"}")
		out("    size: ${row.size.width}x${row.size.height} ${sizeSourceLabel(row.hasSizeOverride)}")
		out("    missing: ${yesNo(row.missing)}")

		when (val check = checkTextureDimensions(row, readFile)) {
			is CliTextureCheck.Checked -> {
				out("    pixels: ${check.width}x${check.height}")
				val refusal = check.refusal

				if (refusal == null) {
					out("    validation: valid (both dimensions are multiples of 8)")
				} else {
					out("    validation: $refusal")
				}
			}

			is CliTextureCheck.Unavailable -> {
				out("    pixels: unknown")
				out("    validation: ${check.reason}")
			}
		}
	}
}

/**
 * Prints the missing texture references, one per line, or a zero count when none are missing.
 *
 * @param List<CliTextureRow> rows The sorted texture rows to filter.
 * @param Function out Receives one output line at a time.
 */
internal fun emitMissingTextures(rows: List<CliTextureRow>, out: (String) -> Unit) {
	val missingRows = rows.filter { row -> row.missing }
	out("missing textures: ${missingRows.size}")

	for (row in missingRows) {
		out("  ${row.code} -> ${row.path ?: "(none)"}")
	}
}

/**
 * Prints the failure metadata and diagnostics for a document that could not be loaded.
 *
 * @param CliDocumentOutcome.Failure failure The failed document outcome.
 * @param Function err Receives one error line at a time.
 */
internal fun emitFailure(failure: CliDocumentOutcome.Failure, err: (String) -> Unit) {
	err("document: ${failure.fileName}")
	err("format: ${failure.formatId}")
	err("status: failed")
	err("error: ${failure.reason}")
	emitDiagnostics(failure.warnings, failure.unresolvedAnimationElements, failure.ignoredKeys, err)
}

/**
 * Prints a structural diff with one section per change category.
 *
 * @param ModelDiffResult diff The comparison result to print.
 * @param Function out Receives one output line at a time.
 */
internal fun emitDiff(diff: ModelDiffResult, out: (String) -> Unit) {
	out("changes: ${yesNo(diff.hasChanges())}")

	if (diff.elementChanges.isNotEmpty()) {
		out("elements:")

		for (change in diff.elementChanges) {
			when (change) {
				is ElementChange.Added -> {
					out("  added ${change.path}")
				}

				is ElementChange.Removed -> {
					out("  removed ${change.path}")
				}

				is ElementChange.Changed -> {
					out("  changed ${change.path}")
					emitDiffFields(change.changes, "    ", out)
				}
			}
		}
	}

	if (diff.animationChanges.isNotEmpty()) {
		out("animations:")

		for (change in diff.animationChanges) {
			when (change) {
				is AnimationChange.Added -> {
					out("  added ${change.name}")
				}

				is AnimationChange.Removed -> {
					out("  removed ${change.name}")
				}

				is AnimationChange.Changed -> {
					out("  changed ${change.name}")
					emitDiffFields(change.changes, "    ", out)
				}
			}
		}
	}

	if (diff.textureChanges.isNotEmpty()) {
		out("textures:")

		for (change in diff.textureChanges) {
			when (change) {
				is TextureChange.Added -> {
					out("  added ${change.code.value}")
				}

				is TextureChange.Removed -> {
					out("  removed ${change.code.value}")
				}

				is TextureChange.Changed -> {
					out("  changed ${change.code.value}")
					emitDiffFields(change.changes, "    ", out)
				}
			}
		}
	}

	if (diff.textureSizeChanges.isNotEmpty()) {
		out("texture sizes:")

		for (change in diff.textureSizeChanges) {
			when (change) {
				is TextureSizeChange.Added -> {
					out("  added ${change.code.value} ${change.size.width}x${change.size.height}")
				}

				is TextureSizeChange.Removed -> {
					out("  removed ${change.code.value} ${change.size.width}x${change.size.height}")
				}

				is TextureSizeChange.Changed -> {
					out("  changed ${change.code.value}")
					emitDiffFields(change.changes, "    ", out)
				}
			}
		}
	}

	if (diff.settingChanges.isNotEmpty()) {
		out("settings:")
		emitDiffFields(diff.settingChanges, "  ", out)
	}
}

/**
 * Prints one changed field per line with the before and after values.
 *
 * @param List<DiffFieldChange> changes The differing fields.
 * @param String indent The leading whitespace for each line.
 * @param Function out Receives one output line at a time.
 */
private fun emitDiffFields(changes: List<DiffFieldChange>, indent: String, out: (String) -> Unit) {
	for (change in changes) {
		out("$indent${change.field}: ${change.before} -> ${change.after}")
	}
}

/**
 * Returns the suffix that says whether a texture size is an override or the document default.
 *
 * @param Boolean hasSizeOverride True when the code has its own size entry.
 * @return String The label suffix.
 */
private fun sizeSourceLabel(hasSizeOverride: Boolean): String = if (hasSizeOverride) "(override)" else "(default)"

/**
 * Returns the yes or no word for a boolean diagnostic flag.
 *
 * @param Boolean value The flag to spell.
 * @return String The word yes or no.
 */
private fun yesNo(value: Boolean): String = if (value) "yes" else "no"