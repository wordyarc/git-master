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
    fun `branches never checked out follow their last commit, newest first`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(
                local("release/1.1.0", lastCommit = 100),
                local("release/1.2.0", lastCommit = 300),
                local("feature/build-logic", lastCommit = 200),
            ),
            remote = emptyList(),
            recent = emptyList(),
        )

        assertEquals(
            listOf("release/1.2.0", "feature/build-logic", "release/1.1.0"),
            list.local.map { it.name },
            "the alphabet would put the oldest release above the newest one",
        )
    }

    @Test
    fun `the checkout history outranks commit dates`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(local("fresh", lastCommit = 900), local("visited", lastCommit = 100)),
            remote = emptyList(),
            recent = listOf("main", "visited"),
        )

        assertEquals(listOf("visited", "fresh"), list.local.map { it.name }, "the branch just left is the one to go back to")
    }

    @Test
    fun `checkout history mentions of deleted branches and commits are ignored`() {
        val list = listOf("alpha", "main", recent = listOf("main", "gone", "4f2a9c1", "alpha"))

        assertEquals(listOf("alpha"), list.local.map { it.name })
    }

    @Test
    fun `a remote branch is listed next to the local branch of the same name and knows about it`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(local("main"), local("feature")),
            remote = listOf(remote("origin/main"), remote("origin/feature"), remote("origin/fix")),
            recent = emptyList(),
        )

        assertEquals(
            listOf("origin/feature" to true, "origin/fix" to false, "origin/main" to true),
            list.remote.map { it.name to it.hasLocal },
            "the local branch may be behind, so the two are different places to go",
        )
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
    fun `a list that fits the recent rows is shown whole`() {
        val list = ordered("feature/a", "feature/b", "feature/c", "feature/d", "fix/e", "fix/f", "fix/g")

        val rows = list.matching(query = "", newName = null).rows

        assertEquals(list.local, rows.local)
        assertEquals(emptyList<BranchItem.Folder>(), rows.folders, "a folder would only hide what there is room for")
    }

    @Test
    fun `beyond the recent rows, branches that share a folder collapse into it`() {
        val rows = gitFlow().matching(query = "", newName = null).rows

        assertEquals(
            RECENT + listOf("bugfix/crash", "bugfix/leak", "spike"),
            rows.local.map { it.name },
            "the most recent branches stay as they are, and two branches are not worth a folder",
        )
        assertEquals(
            listOf(BranchItem.Folder("feature/", size = 5), BranchItem.Folder("release/", size = 3)),
            rows.folders,
            "a folder counts every local branch in it, the recent ones too, because opening it lists them all",
        )
        assertEquals(rows.local + rows.folders, rows.all, "folders come after the branches")
    }

    @Test
    fun `a folder counts the current branch when it lives there`() {
        val list = gitFlow().copy(head = Head("release/2.0"))

        val folders = list.matching(query = "", newName = null).rows.folders

        assertEquals(BranchItem.Folder("release/", size = 4), folders.single { it.name == "release/" }, "opening it shows that branch too")
    }

    @Test
    fun `folders are listed by name, whichever branch was used last`() {
        val list = ordered(*RECENT.toTypedArray(), "zeta/a", "alpha/a", "zeta/b", "alpha/b", "zeta/c", "alpha/c")

        assertEquals(listOf("alpha/", "zeta/"), list.matching("", newName = null).rows.folders.map { it.name })
    }

    @Test
    fun `only the first level of a name makes a folder`() {
        val list = ordered(*RECENT.toTypedArray(), "bot/gradle/a", "bot/gradle/b", "bot/npm/c")

        assertEquals(listOf(BranchItem.Folder("bot/", size = 3)), list.matching("", newName = null).rows.folders)
    }

    @Test
    fun `with grouping switched off the list stays flat`() {
        val list = gitFlow().copy(grouped = false)

        val rows = list.matching(query = "", newName = null).rows

        assertEquals(list.local, rows.local)
        assertEquals(emptyList<BranchItem.Folder>(), rows.folders)
    }

    @Test
    fun `a folder name lists exactly the branches in that folder`() {
        val ranking = folders().matching(query = "feature/", newName = "feature")

        assertEquals(listOf("feature/logout", "feature/login"), ranking.rows.local.map { it.name }, "in the order of the list")
        assertEquals(listOf("origin/feature/remote-only"), ranking.rows.remote.map { it.name })
        assertEquals(BranchItem.Local("feature/logout"), ranking.top)
        assertTrue(ranking.highlights.values.all { it.isEmpty() }, "the folder is the same on every row, marking it says nothing")
    }

    @Test
    fun `text after a folder name filters inside the folder`() {
        val ranking = folders().matching(query = "feature/flag", newName = null)

        assertEquals(emptyList<BranchItem.Local>(), ranking.rows.local, "bugfix/feature-flag is in another folder")

        val inside = folders().matching(query = "feature/out", newName = null)
        val branch = inside.rows.local.single()

        assertEquals("feature/logout", branch.name)
        assertEquals("out", checkNotNull(inside.highlights[branch.id]).joinToString("") { branch.name.substring(it) })
    }

    @Test
    fun `a folder that only a remote has can be listed too`() {
        val rows = folders().matching(query = "bot/", newName = null).rows

        assertEquals(emptyList<BranchItem.Local>(), rows.local)
        assertEquals(listOf("origin/bot/gradle-9"), rows.remote.map { it.name })
    }

    @Test
    fun `a shortened folder name still searches loosely`() {
        val rows = folders().matching(query = "f/log", newName = null).rows

        assertTrue(rows.local.any { it.name == "feature/login" }, "f/ is not a folder, so it is matched as text: ${rows.local}")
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
    fun `a query that starts with the name of a remote searches only that remote`() {
        val list = paired()

        val ranking = list.matching(query = "origin/dev", newName = "origin/dev")

        assertEquals(emptyList<BranchItem.Local>(), ranking.rows.local)
        assertEquals(listOf("origin/develop"), ranking.rows.remote.map { it.name }, "upstream/develop is on another remote")
        assertEquals("origin/", ranking.folder)
        val branch = ranking.rows.remote.single()
        assertEquals("dev", checkNotNull(ranking.highlights[branch.id]).joinToString("") { branch.name.substring(it) })
    }

    @Test
    fun `the name of a remote alone lists all its branches`() {
        val rows = paired().matching(query = "origin/", newName = "origin").rows

        assertEquals(listOf("origin/develop", "origin/feature/login", "origin/fix/login"), rows.all.map { it.name })
    }

    @Test
    fun `a folder after the name of a remote narrows the list to that folder`() {
        val ranking = paired().matching(query = "origin/feature/log", newName = null)

        assertEquals(listOf("origin/feature/login"), ranking.rows.remote.map { it.name })
        assertEquals("origin/feature/", ranking.folder)
    }

    @Test
    fun `a local branch is never named after a remote`() {
        val rows = paired().matching(query = "origin/nothing", newName = "origin/nothing").rows

        assertNull(rows.new, "git could not tell origin/nothing the local branch from the remote one")
        assertEquals(
            BranchItem.Fetch,
            paired().matching(query = "origin/nothing", newName = "origin/nothing", offerFetch = true).rows.fetch,
            "the remote may have the branch by now",
        )
    }

    @Test
    fun `the remote branch of the current one can be checked out`() {
        val ranking = paired().copy(head = Head("develop"), local = emptyList()).matching(query = "origin/develop", newName = null)

        assertEquals("origin/develop", ranking.top?.name)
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
    fun `the current branch is found by the search but is not a row to act on`() {
        val ranking = sample().matching(query = "main", newName = "main")
        val current = checkNotNull(ranking.rows.current) { "searching for the branch one is on must not look like a miss" }

        assertEquals(BranchItem.Current("main"), current)
        assertEquals("main", checkNotNull(ranking.highlights[current.id]).joinToString("") { current.name.substring(it) })
        assertEquals(emptyList<BranchItem>(), ranking.rows.all, "there is nothing to switch to")
        assertNull(ranking.top)
        assertTrue(!ranking.rows.isEmpty, "the popup has a row to show")
    }

    @Test
    fun `the current branch stays out of the list until it is searched for`() {
        assertNull(sample().matching(query = "", newName = null).rows.current, "the header already shows it")
        assertNull(sample().matching(query = "popup", newName = null).rows.current)
    }

    @Test
    fun `an open folder shows the current branch when it lives there`() {
        val list = folders().copy(head = Head("feature/now"))

        val ranking = list.matching(query = "feature/", newName = null)

        assertEquals(BranchItem.Current("feature/now"), ranking.rows.current)
        assertEquals("feature/", ranking.folder)
        assertNull(list.matching(query = "bot/", newName = null).rows.current, "it is in another folder")
    }

    @Test
    fun `only a query that starts with an existing folder is inside a folder`() {
        assertEquals("feature/", folders().matching(query = "feature/log", newName = null).folder)
        assertNull(folders().matching(query = "f/log", newName = null).folder)
        assertNull(folders().matching(query = "spike", newName = null).folder)
        assertNull(folders().matching(query = "", newName = null).folder)
    }

    @Test
    fun `a name that git cannot store next to an existing branch is not offered for creation`() {
        val list = folders()

        assertNull(list.matching("feature", newName = "feature").rows.new, "feature/login already makes feature a folder")
        assertNull(list.matching("feature/", newName = "feature").rows.new, "the IDE drops the trailing slash from the name")
        assertNull(list.matching("spike/next", newName = "spike/next").rows.new, "spike is a branch, it cannot hold branches")
        assertNull(list.matching("main/next", newName = "main/next").rows.new, "neither can the current branch")
        assertEquals(BranchItem.New("feature/next", base = "main"), list.matching("feature/next", newName = "feature/next").rows.new)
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

    private fun gitFlow(): BranchList = ordered(
        *RECENT.toTypedArray(),
        "feature/search",
        "release/1.2",
        "bugfix/crash",
        "feature/export",
        "release/1.1",
        "bugfix/leak",
        "feature/import",
        "release/1.0",
        "spike",
    )

    private fun folders(): BranchList = BranchList(
        head = head,
        local = listOf(local("feature/logout"), local("bugfix/feature-flag"), local("feature/login"), local("spike")),
        remote = listOf(remote("origin/bot/gradle-9"), remote("origin/feature/remote-only")),
    )

    private fun paired(): BranchList = branchListOf(
        head = head,
        current = "main",
        local = listOf(local("main"), local("develop")),
        remote = listOf("origin/develop", "origin/feature/login", "origin/fix/login", "upstream/develop").map { remote(it) },
        recent = emptyList(),
    )

    private fun ordered(vararg names: String): BranchList = BranchList(head, local = names.map { local(it) }, remote = emptyList())

    @Test
    fun `among branches never checked out, stale ones come last, while the checkout history keeps its order`() {
        val list = branchListOf(
            head = head,
            current = "main",
            local = listOf(
                local("feature/merged", lastCommit = 300).copy(isMerged = true),
                local("feature/orphan", lastCommit = 250).copy(tracking = Tracking(isGone = true)),
                local("feature/live", lastCommit = 100),
                local("feature/left", lastCommit = 50).copy(isMerged = true),
            ),
            remote = emptyList(),
            recent = listOf("main", "feature/left"),
        )

        assertEquals(
            listOf("feature/left", "feature/live", "feature/merged", "feature/orphan"),
            list.local.map { it.name },
            "the previous branch stays first even when merged, so Enter after opening still goes back to it",
        )
    }

    @Test
    fun `the overview ends with a row that offers to clean up the stale branches`() {
        val list = BranchList(
            head = head,
            local = listOf(local("live"), local("merged").copy(isMerged = true), local("orphan").copy(tracking = Tracking(isGone = true))),
            remote = emptyList(),
        )

        assertEquals(BranchItem.Cleanup(size = 2), list.overview().cleanup)
        assertNull(list.matching("live", newName = null).rows.cleanup, "a search is about finding a branch, not cleaning up")
        assertNull(BranchList(head, listOf(local("live")), emptyList()).overview().cleanup, "nothing stale, nothing to offer")
    }

    private fun listOf(vararg names: String, recent: List<String>): BranchList =
        branchListOf(head, current = "main", local = names.map { local(it) }, remote = emptyList(), recent = recent)

    private fun local(name: String, isFavorite: Boolean = false, worktree: String? = null, lastCommit: Long? = null) =
        BranchItem.Local(name, isFavorite = isFavorite, worktree = worktree, lastCommit = lastCommit)

    private fun remote(name: String) = BranchItem.Remote(name, remote = name.substringBefore('/'))

    private companion object {
        val RECENT = listOf("feature/popup", "feature/rows", "develop", "task-4", "task-5", "task-6", "task-7")
    }
}
