package at.vintagestory.modelcreator.storage.watchservice

/**
 * A simple file name glob matcher.
 *
 * This covers the Java PathMatcher glob syntax the watcher uses for file names: `*`, `?`, character
 * classes, and brace alternation, without depending on a JVM file system.
 *
 * @property String pattern The original glob pattern.
 */
class GlobPattern(val pattern: String) {
	private val regex: Regex = Regex(toRegex(pattern))

	/**
	 * Tells whether a file name matches this glob.
	 *
	 * @param String fileName The file name to test.
	 * @return Boolean True when the name matches.
	 */
	fun matches(fileName: String): Boolean = regex.matches(fileName)

	private companion object {
		/**
		 * Converts a file name glob into an anchored regular expression.
		 *
		 * @param String glob The glob pattern.
		 * @return String The matching regular expression.
		 */
		fun toRegex(glob: String): String = "^${toRegexFragment(glob)}$"

		/**
		 * Converts a glob fragment without anchors.
		 *
		 * @param String glob The glob fragment.
		 * @return String The matching regular expression fragment.
		 */
		private fun toRegexFragment(glob: String): String {
			val output = StringBuilder()
			var index = 0

			while (index < glob.length) {
				val character = glob[index]

				when (character) {
					'*' -> {
						output.append(".*")
					}

					'?' -> {
						output.append('.')
					}

					'[' -> {
						val closingIndex = findClosingBracket(glob, index)

						if (closingIndex > index) {
							output.append(convertCharacterClass(glob.substring(index + 1, closingIndex)))
							index = closingIndex
						} else {
							output.append("\\[")
						}
					}

					'{' -> {
						val closingIndex = findClosingBrace(glob, index)

						if (closingIndex > index) {
							val alternatives = splitBraceAlternatives(glob.substring(index + 1, closingIndex))
							output.append("(")
							output.append(alternatives.joinToString("|") { alternative -> toRegexFragment(alternative) })
							output.append(")")

							index = closingIndex
						} else {
							output.append("\\{")
						}
					}

					'\\' -> {
						if (index + 1 < glob.length) {
							index += 1
							output.append(Regex.escape(glob[index].toString()))
						} else {
							output.append("\\\\")
						}
					}

					else -> {
						output.append(Regex.escape(character.toString()))
					}
				}

				index += 1
			}

			return output.toString()
		}

		/**
		 * Finds the closing bracket of a character class, treating a leading close bracket as a literal.
		 *
		 * @param String glob The glob text.
		 * @param Int openIndex The index of the opening bracket.
		 * @return Int The closing bracket index, or minus one when unclosed.
		 */
		private fun findClosingBracket(glob: String, openIndex: Int): Int {
			var searchIndex = openIndex + 1

			if (searchIndex < glob.length && glob[searchIndex] == '!') {
				searchIndex++
			}

			if (searchIndex < glob.length && glob[searchIndex] == ']') {
				searchIndex++
			}

			while (searchIndex < glob.length) {
				if (glob[searchIndex] == ']') {
					return searchIndex
				}

				if (glob[searchIndex] == '\\' && searchIndex + 1 < glob.length) {
					searchIndex++
				}

				searchIndex++
			}

			return -1
		}

		/**
		 * Converts a character class body into Java regular expression syntax.
		 *
		 * Java glob uses a leading exclamation mark to negate a class; Java regex uses a caret.
		 *
		 * @param String body The text between the brackets.
		 * @return String The regular expression character class.
		 */
		private fun convertCharacterClass(body: String): String {
			val output = StringBuilder("[")
			var index = 0

			if (body.startsWith("!")) {
				output.append('^')
				index = 1
			}

			while (index < body.length) {
				val character = body[index]

				if (character == '\\' && index + 1 < body.length) {
					output.append('\\')
					output.append(body[index + 1])
					index += 2

					continue
				}

				if (character == '^' || character == '[') {
					output.append('\\')
				}

				output.append(character)
				index++
			}

			output.append(']')

			return output.toString()
		}

		/**
		 * Finds the closing brace of a brace group, allowing nested groups.
		 *
		 * @param String glob The glob text.
		 * @param Int openIndex The index of the opening brace.
		 * @return Int The closing brace index, or minus one when unclosed.
		 */
		private fun findClosingBrace(glob: String, openIndex: Int): Int {
			var depth = 0
			var index = openIndex

			while (index < glob.length) {
				val character = glob[index]

				if (character == '\\') {
					index++
				} else if (character == '{') {
					depth++
				} else if (character == '}') {
					depth--

					if (depth == 0) {
						return index
					}
				}

				index++
			}

			return -1
		}

		/**
		 * Splits a brace body on top-level commas.
		 *
		 * @param String body The text between the braces.
		 * @return List<String> The alternatives in order.
		 */
		private fun splitBraceAlternatives(body: String): List<String> {
			val alternatives = ArrayList<String>()
			val current = StringBuilder()
			var depth = 0
			var index = 0

			while (index < body.length) {
				val character = body[index]

				if (character == '\\' && index + 1 < body.length) {
					current.append(character)
					current.append(body[index + 1])
					index += 2

					continue
				}

				when (character) {
					'{' -> {
						depth++
						current.append(character)
					}

					'}' -> {
						depth--
						current.append(character)
					}

					',' -> {
						if (depth == 0) {
							alternatives.add(current.toString())
							current.clear()
						} else {
							current.append(character)
						}
					}

					else -> {
						current.append(character)
					}
				}

				index++
			}

			alternatives.add(current.toString())

			return alternatives
		}
	}
}