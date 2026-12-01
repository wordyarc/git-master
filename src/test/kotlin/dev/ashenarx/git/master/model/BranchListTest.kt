package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BranchListTest {

    private val head = Head("main")

    @Test
    fun `local branches follow the checkout history, newest first`() {
        val list = listOf("alpha", "beta", "gamma", "main", recent = listOf("main", "gamma", "alpha"))

        assertEquals(
            listOf("gamma", "alpha", "beta"),
            list.local.map { it.name },
            "the branch left last comes first, so Enter right after opening goes back to it",
        )
    }

    @Test
    fun `the current branch is shown in the header only`() {
        val list = listOf("main", "feature", recent = listOf("main", "feature"))

        assertEquals(listOf("feature"), list.local.map { it.name }, "checking out the current branch would do nothing")
    }

    @Test
    fun `a branch revisited several times keeps its latest place`() {
        val list = listOf("alpha", "beta", "main", recent = listOf("main", "alpha", "beta", "alpha"))

        assertEquals(listOf("alpha", "beta"), list.local.map { it.name })
    }

    @Test
    fun `branches never checked out put favorites first and are otherwise alphabetical`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(local("zeta"), local("Beta"), local("alpha"), local("release", isFavorite = true)),
            remote = emptyList(),
            recent = emptyList(),
        )

        assertEquals(listOf("release", "alpha", "Beta", "zeta"), list.local.map { it.name })
    }

    @Test
    fun `checkout history mentions of deleted branches and commits are ignored`() {
        val list = listOf("alpha", "main", recent = listOf("main", "gone", "4f2a9c1", "alpha"))

        assertEquals(listOf("alpha"), list.local.map { it.name })
    }

    @Test
    fun `a remote branch that already has a local counterpart is not listed twice`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(local("main"), local("feature")),
            remote = listOf(remote("origin/main"), remote("origin/feature"), remote("origin/fix")),
            recent = emptyList(),
        )

        assertEquals(listOf("origin/fix"), list.remote.map { it.name }, "the local branch is the one to check out")
    }

    @Test
    fun `the symbolic remote HEAD is not a branch to check out`() {
        val list = branchListOf(head, "main", listOf(local("main")), listOf(remote("origin/HEAD"), remote("origin/fix")), emptyList())

        assertEquals(listOf("origin/fix"), list.remote.map { it.name })
    }

    @Test
    fun `without a query only local branches are shown`() {
        val list = sample()

        val rows = list.matching(query = "", newName = null).rows

        assertEquals(list.local, rows.local)
        assertEquals(emptyList<BranchItem.Remote>(), rows.remote, "remote branches are noise until they are searched for")
        assertNull(rows.new)
    }

    @Test
    fun `a query narrows local and remote branches`() {
        val rows = sample().matching(query = "login", newName = null).rows

        assertEquals(listOf("fix/login-redirect"), rows.local.map { it.name })
        assertEquals(listOf("origin/feature/login-form"), rows.remote.map { it.name })
    }

    @Test
    fun `a remote branch is searched by its name without the remote`() {
        val rows = sample().matching(query = "origin", newName = null).rows

        assertEquals(emptyList<BranchItem.Remote>(), rows.remote, "every remote branch would match its own remote's name")
    }

    @Test
    fun `highlights of a remote branch are placed after the remote's name`() {
        val ranking = sample().matching(query = "form", newName = null)
        val branch = ranking.rows.remote.single()

        val highlighted = checkNotNull(ranking.highlights[branch.id]).joinToString("") { branch.name.substring(it) }

        assertEquals("form", highlighted, "the ranges index the displayed name, which starts with origin/")
    }

    @Test
    fun `the best match is preselected, a local branch winning a tie`() {
        val list = BranchList(head, local = listOf(local("popup")), remote = listOf(remote("origin/popup")))

        val ranking = list.matching(query = "popup", newName = null)

        assertEquals(BranchItem.Local("popup"), ranking.top, "an equally good remote match must not outrank the local branch")
    }

    @Test
    fun `equally good matches keep the checkout history order`() {
        val list = listOf("fix-a", "fix-b", "fix-c", "main", recent = listOf("main", "fix-c", "fix-a"))

        val rows = list.matching(query = "fix", newName = null).rows

        assertEquals(listOf("fix-c", "fix-a", "fix-b"), rows.local.map { it.name })
    }

    @Test
    fun `a name no branch has can be created from the current branch`() {
        val rows = sample().matching(query = "feature/new", newName = "feature/new").rows

        assertEquals(BranchItem.New("feature/new", base = "main"), rows.new)
        assertEquals(rows.new, rows.all.last(), "creating comes after every existing branch")
    }

    @Test
    fun `an existing name is not offered for creation`() {
        val list = sample()

        assertNull(list.matching("fix/login-redirect", newName = "fix/login-redirect").rows.new, "a local branch has it")
        assertNull(list.matching("feature/login-form", newName = "feature/login-form").rows.new, "checking out the remote branch creates it")
        assertNull(list.matching("main", newName = "main").rows.new, "the current branch has it")
    }

    @Test
    fun `a query that matches nothing leaves only the branch to create`() {
        val ranking = sample().matching(query = "zzz", newName = "zzz")

        assertEquals(listOf<BranchItem>(BranchItem.New("zzz", base = "main")), ranking.rows.all)
        assertNull(ranking.top)
    }

    @Test
    fun `a query that is neither a match nor a valid name leaves nothing`() {
        assertTrue(sample().matching(query = "zz zz~", newName = null).rows.isEmpty)
    }

    @Test
    fun `each row leads to the action its kind calls for`() {
        val plain = local("feature")
        val elsewhere = local("hotfix", worktree = "/work/repo-hotfix")
        val tracked = remote("origin/fix")

        assertEquals(SwitchOutcome.Checkout(plain), SwitchOutcome.of(plain))
        assertEquals(
            SwitchOutcome.OpenWorktree(elsewhere, "/work/repo-hotfix"),
            SwitchOutcome.of(elsewhere),
            "git refuses to check out a branch that another worktree holds",
        )
        assertEquals(SwitchOutcome.Track(tracked), SwitchOutcome.of(tracked))
        assertEquals(SwitchOutcome.Create("new"), SwitchOutcome.of(BranchItem.New("new", base = "main")))
    }

    private fun sample(): BranchList = branchListOf(
        head = head,
        current = "main",
        local = listOf(local("main"), local("fix/login-redirect"), local("feature/popup")),
        remote = listOf(remote("origin/feature/login-form"), remote("origin/release/1.0")),
        recent = listOf("main", "feature/popup"),
    )

    private fun listOf(vararg names: String, recent: List<String>): BranchList =
        branchListOf(head, current = "main", local = names.map { local(it) }, remote = emptyList(), recent = recent)

    private fun local(name: String, isFavorite: Boolean = false, worktree: String? = null) =
        BranchItem.Local(name, isFavorite = isFavorite, worktree = worktree)

    private fun remote(name: String) = BranchItem.Remote(name, remote = name.substringBefore('/'))
}
