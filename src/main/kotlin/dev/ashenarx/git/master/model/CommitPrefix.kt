package dev.ashenarx.git.master.model

private val ISSUE_KEY = Regex("[A-Z][A-Z0-9]+-\\d+")

private const val ID = "{id}"

fun issueKeyOf(branch: String): String? = ISSUE_KEY.find(branch)?.value

fun commitPrefixOf(template: String, branch: String?): String? {
    if (template.isEmpty() || branch == null) return null
    if (ID !in template) return template

    return issueKeyOf(branch)?.let { template.replace(ID, it) }
}

fun withCommitPrefix(message: String, previous: String?, next: String?): String? = when {
    message.isEmpty() -> next
    previous != null && previous != next && message.startsWith(previous) -> next.orEmpty() + message.removePrefix(previous)
    else -> null
}
