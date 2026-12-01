package dev.ashenarx.git.master.ui

import androidx.compose.ui.input.key.Key
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.keymap.KeymapUtil
import com.intellij.testFramework.common.ThreadLeakTracker
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.BranchRows
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.HeadState
import dev.ashenarx.git.master.model.SwitchOutcome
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

    private fun threeBranches(): BranchList = branches(popupBranch, loginBranch, remote = listOf(formBranch))

    private fun popup(branches: BranchList): PopupScene {
        val model = BranchSwitcherModel(scope, FakeBranchActions(branches), uiContext = Dispatchers.Unconfined)
        model.load()

        return PopupScene {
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
    }
}
