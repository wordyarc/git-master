package dev.ashenarx.git.master.ui

import androidx.compose.ui.input.key.Key
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.keymap.KeymapUtil
import com.intellij.testFramework.common.ThreadLeakTracker
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.BranchRows
import dev.ashenarx.git.master.model.CommitSummary
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.HeadState
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.Tracking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

@TestApplication
class BranchSwitcherPopupTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val outcomes = mutableListOf<SwitchOutcome>()
    private var dismissed = 0

    private val popupBranch = local("feature/popup")
    private val loginBranch = local("fix/login-redirect")
    private val formBranch = remote("origin/feature/login-form")

    @BeforeEach
    fun allowSkiaCleaner() {
        ThreadLeakTracker.longRunningThreadCreated(ApplicationManager.getApplication(), "Reference Cleaner")
    }

    @AfterEach
    fun cancelScope() {
        scope.cancel("test finished")
    }

    @Test
    fun `the popup opens on the current branch, the search field and the local branches`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                assertNotNull(scene.boundsOf("main"), "the header says which branch is being left")
                assertNotNull(scene.boundsOf("Search branches or type a new name"), "an empty field says what it is for")
                assertNotNull(scene.boundsOf("feature/popup"))
                assertNotNull(scene.boundsOf("fix/login-redirect"))
                assertNull(scene.boundsOf("origin/feature/login-form"), "remote branches appear only when searched for")
                assertNull(scene.boundsOf("Remote"))
            }
        }
    }

    @Test
    fun `enter right after opening switches back to the previous branch`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Checkout(popupBranch)), outcomes)
    }

    @Test
    fun `typed text narrows the list and brings in remote branches under their own header`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.type("login")
                scene.frames()

                assertNull(scene.boundsOf("feature/popup"), "a row that does not match must leave the list")
                val local = checkNotNull(scene.boundsOf("fix/login-redirect"))
                val header = checkNotNull(scene.boundsOf("Remote"))
                val remote = checkNotNull(scene.boundsOf("origin/feature/login-form"))
                assertTrue(local.top < header.top && header.top < remote.top, "local matches come first, then the remote ones")
            }
        }
    }

    @Test
    fun `enter checks out what was typed even when the keys arrive before the next frame`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.type("form")
                scene.press(Key.Enter)
            }
        }

        assertEquals(
            listOf<SwitchOutcome>(SwitchOutcome.Track(formBranch)),
            outcomes,
            "Enter must act on the text already typed, not on the query of an earlier frame",
        )
    }

    @Test
    fun `a new name is offered for creation from the current branch`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.type("hotfix")
                scene.frames()

                assertNotNull(scene.boundsOf("Create branch “hotfix”"))
                assertNotNull(scene.boundsOf("from main"), "the row says what the branch starts from")

                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Create("hotfix")), outcomes)
    }

    @Test
    fun `a click checks out the clicked branch, not the selected one`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.click("fix/login-redirect")
                scene.frames()
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Checkout(loginBranch)), outcomes)
    }

    @Test
    fun `the arrows move the selection and the footer follows it`() {
        val elsewhere = local("release/1.0", worktree = "/work/repo-release")

        runInEdtAndWait {
            popup(branches(popupBranch, elsewhere)).use { scene ->
                scene.frames()
                assertTrue(scene.texts().any { it == "$ENTER checkout" }, "expected the checkout hint in ${scene.texts()}")

                scene.press(Key.DirectionDown)
                scene.frames()

                assertTrue(scene.texts().any { it == "$ENTER open worktree" }, "expected the worktree hint in ${scene.texts()}")
                assertNotNull(scene.boundsOf("/work/repo-release"), "the footer says where the worktree is")

                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.OpenWorktree(elsewhere, "/work/repo-release")), outcomes)
    }

    @Test
    fun `a branch held by another worktree is marked with the worktree's directory`() {
        runInEdtAndWait {
            popup(branches(local("release/1.0", worktree = "/work/repo-release"))).use { scene ->
                scene.frames()

                assertNotNull(scene.boundsOf("repo-release"))
                assertEquals(1, scene.imagesDescribed("Checked out in another worktree").size)
            }
        }
    }

    @Test
    fun `incoming and outgoing commits are marked on the branch that has them`() {
        val diverged = local("feature/popup", hasIncoming = true, hasOutgoing = true)

        runInEdtAndWait {
            popup(branches(diverged, loginBranch)).use { scene ->
                scene.frames()
                val row = checkNotNull(scene.boundsOf("feature/popup"))

                val incoming = scene.imagesDescribed("Incoming commits").single()
                val outgoing = scene.imagesDescribed("Outgoing commits").single()

                assertEquals(row.center.y, incoming.center.y, 2f, "the mark belongs to the row of the branch")
                assertEquals(row.center.y, outgoing.center.y, 2f)
            }
        }
    }

    @Test
    fun `a favorite branch is marked as one`() {
        runInEdtAndWait {
            popup(branches(local("release", isFavorite = true), loginBranch)).use { scene ->
                scene.frames()

                assertEquals(1, scene.imagesDescribed("Favorite").size)
            }
        }
    }

    @Test
    fun `the header tells a detached head, the sync state and the repository apart`() {
        val head = Head("4f2a9c1e", HeadState.DETACHED, hasIncoming = true, repository = "backend")

        runInEdtAndWait {
            popup(branches(popupBranch, head = head)).use { scene ->
                scene.frames()

                assertNotNull(scene.boundsOf("4f2a9c1e"))
                assertNotNull(scene.boundsOf("detached"))
                assertNotNull(scene.boundsOf("backend"), "with several repositories the header names the one in use")
                assertEquals(1, scene.imagesDescribed("Incoming commits").size)
            }
        }
    }

    @Test
    fun `a repository with one branch explains what typing does`() {
        runInEdtAndWait {
            popup(branches()).use { scene ->
                scene.frames()

                assertTrue(scene.texts().any { it.startsWith("No other local branches") }, "got ${scene.texts()}")
                assertFalse(scene.texts().any { ENTER in it }, "there is nothing for Enter to act on")
            }
        }
    }

    @Test
    fun `a query that is neither a branch nor a valid name says so`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.type("zz~")
                scene.frames()

                assertNotNull(scene.boundsOf("No matching branches"))
            }
        }
    }

    @Test
    fun `escape clears the query and only then closes the popup`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()
                scene.type("login")
                scene.frames()

                scene.press(Key.Escape)
                scene.frames()

                assertNotNull(scene.boundsOf("feature/popup"), "the full list is back")
                assertEquals(0, dismissed)

                scene.press(Key.Escape)
            }
        }

        assertEquals(1, dismissed)
    }

    @Test
    fun `a row selected below the view is scrolled into it`() {
        val many = (0 until 40).map { local("branch%02d".format(it)) }

        runInEdtAndWait {
            popup(branches(*many.toTypedArray())).use { scene ->
                scene.frames()
                assertNull(scene.boundsOf("branch39"), "the last row starts out of view")

                scene.press(Key.DirectionUp)
                scene.frames(30)

                assertNotNull(scene.boundsOf("branch39"), "wrapping to the last row has to bring it on screen")
            }
        }
    }

    @Test
    fun `list rows map to lazy list indices around the remote header`() {
        val rows = BranchRows(local = listOf(popupBranch, loginBranch), remote = listOf(formBranch))

        assertEquals(0, rows.rowIndexOf(popupBranch.id))
        assertEquals(3, rows.rowIndexOf(formBranch.id), "the header takes the index between the sections")
        assertEquals(2, rows.revealStart(3), "revealing the first remote branch reveals its header too")
        assertEquals(-1, rows.rowIndexOf("local:gone"))
        assertEquals(-1, rows.rowIndexOf(null))
    }

    @Test
    fun `the current branch row shifts the rows below it and is revealed with the first of them`() {
        val rows = BranchRows(local = listOf(popupBranch), remote = listOf(formBranch), current = BranchItem.Current("main"))

        assertEquals(1, rows.rowIndexOf(popupBranch.id))
        assertEquals(3, rows.rowIndexOf(formBranch.id), "after the current row, one local row and the header")
        assertEquals(0, rows.revealStart(1), "going back to the first match must not leave the current row scrolled away")
        assertEquals(2, rows.revealStart(3))
    }

    @Test
    fun `folder rows follow the branches without a header of their own`() {
        val rows = BranchRows(local = listOf(popupBranch, loginBranch), folders = listOf(FEATURE_FOLDER))

        assertEquals(2, rows.rowIndexOf(FEATURE_FOLDER.id))
        assertEquals(2, rows.revealStart(2))
    }

    @Test
    fun `the folders of a branch name are set apart from its last part`() {
        runInEdtAndWait {
            popup(branches(popupBranch, local("develop"))).use { scene ->
                scene.frames()

                assertEquals(listOf(0 until "feature/".length), scene.spansOf("feature/popup"), "only the folders are restyled")
                assertEquals(emptyList<IntRange>(), scene.spansOf("develop"), "a name without folders is shown as it is")
            }
        }
    }

    @Test
    fun `less recently used branches that share a folder are collapsed into one row`() {
        runInEdtAndWait {
            popup(foldedBranches()).use { scene ->
                scene.frames()

                val branch = checkNotNull(scene.boundsOf("spike")) { "a branch without a folder stays a row" }
                val folder = checkNotNull(scene.boundsOf("feature/"))
                assertTrue(branch.bottom <= folder.top, "folders come after the branches")
                assertEquals(1, scene.imagesDescribed("3 branches").size, "the row says how much it hides")
                assertNull(scene.boundsOf("feature/login"), "the folder stands for its branches")
            }
        }
    }

    @Test
    fun `enter on a folder lists its branches and escape returns to the folder`() {
        runInEdtAndWait {
            popup(foldedBranches()).use { scene ->
                scene.frames()
                scene.press(Key.DirectionUp)
                scene.frames()
                assertTrue(scene.texts().any { it == "$ENTER show branches" }, "expected the folder hint in ${scene.texts()}")

                scene.press(Key.Enter)
                scene.frames()

                assertNotNull(scene.boundsOf("feature/login"))
                assertNull(scene.boundsOf("spike"), "only the folder is listed")
                assertEquals(emptyList<SwitchOutcome>(), outcomes, "opening a folder switches nothing")

                scene.press(Key.Escape)
                scene.frames()

                assertNotNull(scene.boundsOf("spike"), "the whole list is back")
                assertEquals(0, dismissed)

                scene.press(Key.Enter)
                scene.frames()

                assertNotNull(scene.boundsOf("feature/login"), "the folder that was left is selected again")
            }
        }
    }

    @Test
    fun `the arrows step into a folder and back, and the footer says how to get out`() {
        runInEdtAndWait {
            popup(foldedBranches()).use { scene ->
                scene.frames()
                scene.press(Key.DirectionUp)
                scene.frames()
                assertFalse(scene.texts().any { it == "$ESCAPE all branches" }, "there is nothing to go back to yet")

                assertTrue(scene.press(Key.DirectionRight))
                scene.frames()

                assertNotNull(scene.boundsOf("feature/login"))
                assertTrue(scene.texts().any { it == "$ESCAPE all branches" }, "expected the way back in ${scene.texts()}")
                assertTrue(scene.texts().any { it == "$ENTER checkout" }, "the hint for the selected branch stays")

                assertTrue(scene.press(Key.DirectionLeft))
                scene.frames()

                assertNull(scene.boundsOf("feature/login"))
                assertTrue(scene.texts().any { it == "$ENTER show branches" }, "the folder is selected again: ${scene.texts()}")
            }
        }

        assertEquals(emptyList<SwitchOutcome>(), outcomes)
        assertEquals(0, dismissed)
    }

    @Test
    fun `a row says how long ago the branch was last committed to`() {
        val recent = local("feature/popup", lastCommit = NOW - 2 * DAY)
        val stale = local("fix/login-redirect", lastCommit = NOW - 70 * DAY)
        val unknown = local("spike")

        runInEdtAndWait {
            popup(branches(recent, stale, unknown, remote = listOf(remote("origin/feature/login-form", lastCommit = NOW - 3 * HOUR)))).use { scene ->
                scene.frames()

                assertEquals(checkNotNull(scene.boundsOf("feature/popup")).center.y, checkNotNull(scene.boundsOf("2d")).center.y, 2f)
                assertEquals(checkNotNull(scene.boundsOf("fix/login-redirect")).center.y, checkNotNull(scene.boundsOf("2mo")).center.y, 2f)
                assertTrue(scene.boundsOf("2d")!!.left > scene.boundsOf("feature/popup")!!.left, "the age trails the name")

                scene.type("form")
                scene.frames()

                assertNotNull(scene.boundsOf("3h"), "a remote branch shows its age as well")
            }
        }
    }

    @Test
    fun `searching for the current branch shows it as a row that cannot be acted on`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                scene.type("main")
                scene.frames()

                assertNotNull(scene.boundsOf("current"), "the branch exists, it is just the one checked out")
                assertNull(scene.boundsOf("No matching branches"))
                assertFalse(scene.texts().any { ENTER in it }, "there is nothing for Enter to act on: ${scene.texts()}")

                scene.click("current")
                scene.press(Key.Enter)
                scene.frames()
            }
        }

        assertEquals(emptyList<SwitchOutcome>(), outcomes)
        assertEquals(0, dismissed)
    }

    @Test
    fun `the current branch row leads the matches without taking the selection`() {
        runInEdtAndWait {
            popup(branches(local("maintenance"), local("domain"))).use { scene ->
                scene.frames()

                scene.type("main")
                scene.frames()

                val current = checkNotNull(scene.boundsOf("current"))
                val match = checkNotNull(scene.boundsOf("maintenance"))
                assertTrue(current.bottom <= match.top + 1, "where you are comes before where you can go")

                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Checkout(local("maintenance"))), outcomes)
    }

    @Test
    fun `a click opens a folder`() {
        runInEdtAndWait {
            popup(foldedBranches()).use { scene ->
                scene.frames()

                scene.click("feature/")
                scene.frames()

                assertNotNull(scene.boundsOf("feature/logout"))
            }
        }

        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `a row counts the commits it is behind and ahead of its upstream and says when that is gone`() {
        val diverged = local("feature/popup", tracking = Tracking(ahead = 2, behind = 3))
        val orphan = local("fix/login-redirect", tracking = Tracking(isGone = true))

        runInEdtAndWait {
            popup(branches(diverged, orphan)).use { scene ->
                scene.frames()
                val row = checkNotNull(scene.boundsOf("feature/popup"))

                assertEquals(row.center.y, checkNotNull(scene.boundsOf("↓3")).center.y, 2f)
                assertEquals(row.center.y, checkNotNull(scene.boundsOf("↑2")).center.y, 2f)
                assertEquals(1, scene.imagesDescribed("3 incoming commits").size)
                assertEquals(
                    checkNotNull(scene.boundsOf("fix/login-redirect")).center.y,
                    checkNotNull(scene.boundsOf("gone")).center.y,
                    2f,
                )
            }
        }
    }

    @Test
    fun `the header says at its right edge when the remote branches were last fetched`() {
        val head = Head("develop", repository = "backend")

        runInEdtAndWait {
            popup(threeBranches().copy(head = head, canFetch = true, fetchedAt = NOW - 3 * HOUR), width = WIDTH).use { scene ->
                scene.frames()

                val fetched = checkNotNull(scene.boundsOf("fetched 3h ago"))
                val repository = checkNotNull(scene.boundsOf("backend"))
                assertTrue(fetched.right >= WIDTH - EDGE, "the status ends where the row ends, not mid-row: $fetched")
                assertTrue(repository.right <= fetched.left, "the repository comes before the status")
            }
        }
    }

    @Test
    fun `a long current branch name gives way to the fetch status`() {
        val head = Head("feature/TASK-123-a-branch-name-long-enough-to-fill-the-whole-header-by-itself")

        runInEdtAndWait {
            popup(threeBranches().copy(head = head, canFetch = true, fetchedAt = NOW - 3 * HOUR), width = WIDTH).use { scene ->
                scene.frames()

                val fetched = checkNotNull(scene.boundsOf("fetched 3h ago"))
                assertTrue(fetched.right <= WIDTH && fetched.right >= WIDTH - EDGE, "the name is cut, the status stays whole: $fetched")
            }
        }
    }

    @Test
    fun `a repository without remotes says nothing about fetching`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()

                assertFalse(scene.texts().any { "fetch" in it }, "got ${scene.texts()}")
            }
        }
    }

    @Test
    fun `a name that matches nothing offers a fetch above the new branch, and enter starts it`() {
        val actions = FakeBranchActions(threeBranches().copy(canFetch = true))
        actions.fetchGate = CompletableDeferred()

        runInEdtAndWait {
            popup(threeBranches().copy(canFetch = true), actions).use { scene ->
                scene.frames()

                scene.type("colleague")
                scene.frames()

                val fetch = checkNotNull(scene.boundsOf("Fetch and search again"))
                val create = checkNotNull(scene.boundsOf("Create branch “colleague”"))
                assertTrue(fetch.bottom <= create.top + 1, "fetching comes before creating")
                assertTrue(scene.texts().any { it == "$ENTER fetch" }, "expected the fetch hint in ${scene.texts()}")

                scene.press(Key.Enter)
                scene.frames()

                assertTrue(scene.texts().count { it == "fetching…" } == 2, "the row and the header both say so: ${scene.texts()}")
                actions.fetchGate?.complete(Unit)
            }
        }

        assertEquals(1, actions.fetches)
        assertEquals(emptyList<SwitchOutcome>(), outcomes, "a fetch keeps the popup open")
    }

    @Test
    fun `alt-enter lists what can be done with the branch and escape returns to the list`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()
                assertTrue(scene.texts().any { it == "$ALT_ENTER actions" }, "the footer says where the actions are: ${scene.texts()}")

                scene.press(Key.Enter, alt = true)
                scene.frames()

                assertNotNull(scene.boundsOf("Compare with main"))
                assertNotNull(scene.boundsOf("Delete"))
                assertNotNull(scene.boundsOf("feature/popup"), "the line above the actions names the branch")
                assertNull(scene.boundsOf("fix/login-redirect"), "the other branches are out of the way")
                assertTrue(scene.texts().any { it == "$ESCAPE back" }, "got ${scene.texts()}")

                scene.press(Key.Escape)
                scene.frames()

                assertNotNull(scene.boundsOf("fix/login-redirect"))
                assertNull(scene.boundsOf("Compare with main"))
            }
        }

        assertEquals(0, dismissed)
    }

    @Test
    fun `a new name for the branch is typed into the field`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()
                scene.press(Key.Enter, alt = true)
                scene.frames()

                scene.click("Rename…")
                scene.frames()

                assertNotNull(scene.boundsOf("Rename feature/popup"))
                assertNotNull(scene.boundsOf("Type a new name that no other branch has"))

                scene.type("-v2")
                scene.frames()

                assertNotNull(scene.boundsOf("Rename “feature/popup” to “feature/popup-v2”"))
                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Rename("feature/popup", "feature/popup-v2")), outcomes)
    }

    @Test
    fun `shift-enter names a new branch that starts from the selected one`() {
        runInEdtAndWait {
            popup(threeBranches()).use { scene ->
                scene.frames()
                assertTrue(scene.texts().any { it == "$SHIFT_ENTER new branch" }, "got ${scene.texts()}")

                scene.press(Key.Enter, shift = true)
                scene.frames()

                assertNotNull(scene.boundsOf("New branch from feature/popup"))
                assertNotNull(scene.boundsOf("Type a name that no other branch has"), "the folder alone is not a name")

                scene.type("popup-v2")
                scene.frames()

                assertNotNull(scene.boundsOf("Create branch “feature/popup-v2”"))
                assertNotNull(scene.boundsOf("from feature/popup"))
                scene.press(Key.Enter)
            }
        }

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Create("feature/popup-v2", startPoint = "feature/popup")), outcomes)
    }

    @Test
    fun `stale branches are marked and the overview offers to clean them up`() {
        val merged = local("feature/merged").copy(isMerged = true)
        val orphan = local("fix/orphan", tracking = Tracking(isGone = true))

        runInEdtAndWait {
            popup(branches(popupBranch, merged, orphan)).use { scene ->
                scene.frames()

                assertEquals(
                    checkNotNull(scene.boundsOf("feature/merged")).center.y,
                    checkNotNull(scene.boundsOf("merged")).center.y,
                    2f,
                )
                val cleanup = checkNotNull(scene.boundsOf("Clean Up Stale Branches…"))
                assertTrue(checkNotNull(scene.boundsOf("fix/orphan")).bottom <= cleanup.top, "the offer comes after the branches")
                assertEquals(1, scene.imagesDescribed("2 stale branches").size)

                scene.click("Clean Up Stale Branches…")
            }
        }

        assertEquals(1, outcomes.size)
        assertEquals(listOf(merged, orphan), (outcomes.single() as SwitchOutcome.CleanUp).candidates.map { it.branch })
    }

    @Test
    fun `the footer names the last commit of the selected branch and a row says it has stashes`() {
        val described = local("feature/popup").copy(summary = CommitSummary("Fix token refresh", "Anna"), stashes = 2)

        runInEdtAndWait {
            popup(branches(described, loginBranch)).use { scene ->
                scene.frames()

                assertNotNull(scene.boundsOf("Fix token refresh · Anna"))
                assertEquals(checkNotNull(scene.boundsOf("feature/popup")).center.y, checkNotNull(scene.boundsOf("2 stashes")).center.y, 2f)
            }
        }
    }

    private fun threeBranches(): BranchList = branches(popupBranch, loginBranch, remote = listOf(formBranch))

    private fun popup(
        branches: BranchList,
        actions: FakeBranchActions = FakeBranchActions(branches),
        width: Int = WIDTH,
    ): PopupScene {
        val model = BranchSwitcherModel(scope, actions, uiContext = Dispatchers.Unconfined, openedAt = NOW)
        model.load()

        return PopupScene(width = width) {
            BranchSwitcherPopup(
                model = model,
                toggle = emptyList(),
                onClose = { dismissed++ },
                onResult = { outcomes += it },
            )
        }
    }

    private companion object {
        val ENTER: String = KeymapUtil.getKeystrokeText(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0))
        val ESCAPE: String = KeymapUtil.getKeystrokeText(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0))
        val ALT_ENTER: String = KeymapUtil.getKeystrokeText(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.ALT_DOWN_MASK))
        val SHIFT_ENTER: String = KeymapUtil.getKeystrokeText(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK))

        const val NOW = 1_800_000_000L
        const val WIDTH = 420
        const val EDGE = 24
        const val HOUR = 3600L
        const val DAY = 24 * HOUR
    }
}
