<h1 align="center">Git Master</h1>

<p align="center">
  Switch Git branches from a compact keyboard-driven popup.
</p>

---

Git Master is an IntelliJ Platform plugin for switching branches without walking through the VCS menus.

Press <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>`</kbd> (<kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>`</kbd> on macOS). Local
branches are listed from the most recently checked out, and the branch you were on before the current one is already
selected, so <kbd>Enter</kbd> switches back to it. Branches that were never checked out follow by their last commit,
newest first. Type to filter local and remote branches by name. Search tolerates common typos and supports
keyboard-layout correction.

## Shortcuts

| Key                                                                  | Action                                    |
|----------------------------------------------------------------------|-------------------------------------------|
| <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>`</kbd>                          | Open or close the popup                   |
| Type                                                                 | Filter local and remote branches by name  |
| <kbd>Up</kbd> / <kbd>Down</kbd>                                      | Move the selection                        |
| <kbd>Page Up</kbd> / <kbd>Page Down</kbd>                            | Move the selection by a page              |
| <kbd>Enter</kbd> or a click                                          | Check out the selected branch             |
| <kbd>Shift</kbd>+<kbd>Enter</kbd>                                    | Start a new branch from the selected one  |
| <kbd>Alt</kbd>+<kbd>Enter</kbd>                                      | Show the actions for the selected branch  |
| <kbd>Enter</kbd>, <kbd>Right</kbd> or a click on a folder            | List the branches in the folder           |
| <kbd>Left</kbd> in a folder                                          | Return to all branches                    |
| <kbd>Esc</kbd>                                                       | Clear the search, then close the popup    |
| <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>Y</kbd>                          | Fetch the remote branches                 |

On macOS, the default shortcut is <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>`</kbd>. Fetching uses the shortcut of the IDE's
**Synchronize** action, <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>Y</kbd> or <kbd>Cmd</kbd>+<kbd>Opt</kbd>+<kbd>Y</kbd> by default.

What <kbd>Enter</kbd> does depends on the selected row:

- A local branch is checked out.
- A remote branch is checked out as a new local branch.
- A name that matches no branch is created from the current branch and checked out.
- A branch that is checked out in another worktree opens that worktree instead.
- A folder lists its branches.

Each row shows how long ago the branch was last committed to, for example `2d` or `3w`. The branch you are on is not
in the list, because there is nothing to switch to; searching for it shows it as a row marked *current*.

Below the list, the footer names the last commit of the selected branch and its author, which tells apart branches with
similar names. A row marked *stash* or *2 stashes* has stashes that were made on that branch; checking it out from the
popup shows a notification with **Unstash…**, which opens the IDE's Unstash Changes dialog.

## Remote branches

Rows and the header count the commits a branch is behind (`↓3`) and ahead (`↑2`) of its upstream, as of the last
fetch. A branch whose upstream was deleted from the remote is marked *gone*. The header says when the remote branches
were last fetched, and the IDE's **Synchronize** shortcut fetches them without leaving the popup; the list updates when
the fetch is done.

A name that matches no branch may still be a branch someone pushed after your last fetch. Unless the remote branches
were fetched in the last ten minutes, such a search offers **Fetch and search again** above the branch to create, and
<kbd>Enter</kbd> fetches first. If the fetch brings the branch in, it is selected; otherwise the next <kbd>Enter</kbd>
creates the new branch.

## New branch from another one

A name that matches no branch creates a branch from the current one. To start from another branch, select it and
press <kbd>Shift</kbd>+<kbd>Enter</kbd>, or choose **New Branch from** in its actions. The search field then takes the
name of the new branch, with the folder already typed:

- from `develop` in a git flow repository, `feature/`;
- from `master` or `main` in a git flow repository, `hotfix/`;
- from any other branch, its own folder, so `feature/login` suggests `feature/`.

A repository counts as git flow when it has a `develop` branch, locally or on the remote, or `gitflow.*` settings in
its Git config; the settings written by `git flow init` name the branches and prefixes. A branch started from a remote
branch begins at its last commit but does not track it, so pushing it creates a branch of its own on the remote.
<kbd>Esc</kbd> returns to where you started.

## Branch actions

<kbd>Alt</kbd>+<kbd>Enter</kbd> on a branch replaces the list with what can be done with that branch; typing narrows
the actions by name and <kbd>Esc</kbd> returns to the list as it was.

| Action                                  | Local branch | Remote branch |
|-----------------------------------------|:------------:|:-------------:|
| New Branch from it                      |      ✓       |       ✓       |
| Compare with the current branch         |      ✓       |       ✓       |
| Show Diff with Working Tree             |      ✓       |       ✓       |
| Open the issue named in the branch      |      ✓       |       ✓       |
| Merge into the current branch           |      ✓       |       ✓       |
| Rebase the current branch onto it       |      ✓       |       ✓       |
| Add to Favorites, Remove from Favorites |      ✓       |               |
| Rename                                  |      ✓       |               |
| Delete                                  |      ✓       |               |

Merge and rebase need a current branch, so they are not offered on a detached head. A branch that is checked out in
another worktree cannot be deleted from here. **Rename** takes the new name in the search field and refuses a name
another branch already has. The issue is found with the patterns under **Settings | Version Control | Issue
Navigation**, the same ones that turn issue numbers in commit messages into links.

Everything except the favorite toggle closes the popup first and then runs through the IDE's Git integration, so
deleting a branch shows the usual notification with **Restore**, and merging a local branch offers to delete it.

## Cleaning up

A local branch is *stale* when it is already merged or when the branch it tracks was deleted from the remote (*gone*,
which a fetch with pruning reveals). Merged means that its commits are in `develop`, `master` or `main`, locally or on
the remote; in a git flow repository the base branches are the ones `git flow init` named. A branch that points at the
same commit as a base branch has nothing of its own yet and is not counted, so a branch created a minute ago is safe.

Stale rows are marked *merged* or *gone*, and among the branches never checked out they come last. When there are any,
the list ends with **Clean Up Stale Branches…**, which opens the same dialog as **Git | Clean Up Branches…**: every
stale branch with a checkbox and the reason it is listed. Recently checked out and favorite branches are listed but not
selected, and a branch checked out in another worktree is not listed. **Delete** goes through the IDE's Git
integration, so the notification that follows can restore what was deleted.

## Folders

In a branch name such as `feature/login-form`, the folders are dimmed so that the last part stands out.

The seven most recent branches are always listed in full. Below them, three or more local branches that share a
first-level folder, for example `feature/`, `bugfix/` or `release/`, collapse into one folder row with the number of
branches in it. <kbd>Enter</kbd> or <kbd>Right</kbd> on a folder puts its name into the search field and lists its
branches; <kbd>Esc</kbd> or <kbd>Left</kbd> returns to the folder. Typing `feature/` by hand does the same, and
anything typed after the slash filters inside the folder or names a new branch in it. Once something is typed after
the slash, <kbd>Left</kbd> moves the caret again.

Folders follow the **Group By Directory** option of the IDE's Branches popup: with the option off, the list stays flat.

## Checkout

Checkouts go through the IDE's own Git integration, so Smart Checkout, notifications and rollback work as they do for
the built-in Branches popup. In a project with several repositories the popup works on the repository shown in the
toolbar's branch widget, and follows the **Execute Branch Operations on All Roots** setting.

## Commit message prefix

Branch names often carry the key of an issue, such as `feature/TASK-123-login`. Under **Settings | Version Control |
Git Master**, the **Prefix** field takes a template where `{id}` stands for that key: `{id} `, `{id}: ` or `[{id}] `.
A preview below the field shows what a message on the current branch would start with.

With a template set, a new commit message on such a branch starts with the prefix, unless the changelist already holds
a draft. When you switch branches while writing, the prefix of the old branch at the start of the message is replaced
by the new one, or dropped on a branch without a key; a message that does not start with the old prefix is left alone.
The template is empty by default, so commit messages are untouched until you set it. It is stored in
`.idea/gitMaster.xml`, so a team that keeps `.idea` in version control shares it. A Git `commit.template`, when set,
takes precedence.

## Configuration

The shortcut can be changed under **Settings | Keymap** by searching for **Switch Branch**. The actions are also
available from the **Git** menu: **Switch Branch** and **Clean Up Branches…**.

## Requirements

- IntelliJ Platform IDE version 2026.2 or 2026.3 with the bundled Git plugin enabled.

## License

[Apache License 2.0](LICENSE)
