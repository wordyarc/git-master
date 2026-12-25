<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/logo_dark.svg">
    <img src="docs/images/logo.svg" width="112" height="112" alt="Git Master logo">
  </picture>
</p>

<h1 align="center">Git Master</h1>

<p align="center">
  Switch Git branches from a compact keyboard-driven popup.
</p>

---

Git Master is an IntelliJ Platform plugin that lists your Git branches in the order you use them.

Press <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>&#96;</kbd> (<kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>&#96;</kbd> on macOS). The
branch you were on before the current one is already selected, so <kbd>Enter</kbd> switches back to it. Other recently
checked out branches come next, then the rest by their last commit. Type to find local and remote branches by name:
search tolerates typos and corrects the keyboard layout.

## Installation

In the IDE, open **Settings | Plugins | Marketplace**, search for **Git Master** and click **Install**.

## Screenshots

<p align="center">
  <img src="docs/images/popup.png"
       alt="The Git Master popup over the editor, with the search matching a release and a feature branch">
</p>

<p align="center">
  <img src="docs/images/search.png" width="49%"
       alt="Remote branches found by the typed search, with the matched characters highlighted">
  <img src="docs/images/actions.png" width="49%"
       alt="The actions for the selected branch, opened with Alt+Enter">
</p>

## Shortcuts

| Key                                                                         | Action                                   |
|-----------------------------------------------------------------------------|------------------------------------------|
| <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>&#96;</kbd>                             | Open or close the popup                  |
| Type                                                                        | Find local and remote branches by name   |
| <kbd>Up</kbd> / <kbd>Down</kbd>, <kbd>Page Up</kbd> / <kbd>Page Down</kbd>  | Move the selection                       |
| <kbd>Enter</kbd> or a click                                                 | Check out the selected branch            |
| <kbd>Shift</kbd>+<kbd>Enter</kbd>                                           | Start a new branch from the selected one |
| <kbd>Alt</kbd>+<kbd>Enter</kbd>                                             | Show the actions for the selected branch |
| <kbd>Right</kbd> / <kbd>Left</kbd>                                          | Open or leave a folder                   |
| <kbd>Esc</kbd>                                                              | Clear the search, then close the popup   |
| **Synchronize**: <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>Y</kbd>                | Fetch the remote branches                |

On macOS, the popup opens with <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>&#96;</kbd> and fetches with
<kbd>Cmd</kbd>+<kbd>Opt</kbd>+<kbd>Y</kbd>.

<kbd>Enter</kbd> acts on the selected row:

- a local branch is checked out;
- a remote branch is checked out as a new local branch, or updates the local branch of the same name;
- a name that matches no branch is created from the current branch and checked out;
- a branch checked out in another worktree opens that worktree;
- a folder lists its branches.

Checkouts and branch actions go through the IDE's own Git integration, so Smart Checkout, notifications and rollback
work as they do in the built-in Branches popup. With several repositories, the popup works on the one shown in the
toolbar's branch widget and follows the **Execute Branch Operations on All Roots** setting.

## The list

Each row shows how long ago the branch was last committed to, such as `2d` or `3w`, and marks what needs attention:

- `↓3` `↑2`: commits behind and ahead of the upstream, as of the last fetch;
- *gone*: the upstream was deleted from the remote;
- *merged*: the commits are already in `develop`, `master` or `main`;
- *stash*: stashes were saved on the branch, and checking it out from the popup offers to unstash them.

The footer names the last commit of the selected branch and its author. The current branch is not listed, but
searching for it shows a row marked *current*.

Beyond the seven most recent branches, three or more local branches that share a folder such as `feature/` collapse
into one folder row. Opening a folder types its name into the search, and typing `feature/` yourself does the same.
Folders follow the **Group By Directory** option of the IDE's Branches popup.

## Remote branches

A search lists remote branches under the local ones, also when both have the same name. Checking out `origin/develop`
switches to `develop` and moves it to where `origin/develop` was at the last fetch, without going to the network. If
`develop` has commits that `origin/develop` lacks, the IDE asks whether to rebase or drop them. Type `origin/` to search
only the branches of that remote.

The header says when the remote branches were last fetched. The **Synchronize** shortcut fetches them without leaving
the popup. When a search matches no branch and the last fetch is more than ten minutes old, the list offers **Fetch and
search again**, so a branch pushed after your last fetch is found rather than created again.

## New branch from another one

<kbd>Shift</kbd>+<kbd>Enter</kbd> on a branch turns the search field into the name of a new branch started from it. In a
git flow repository, one with a `develop` branch or `gitflow.*` settings, `feature/` is already typed for a branch from
`develop` and `hotfix/` for one from `master` or `main`. Elsewhere, the selected branch's own folder is typed. A branch
started from a remote branch does not track it, so pushing it creates a branch of its own.

## Branch actions

<kbd>Alt</kbd>+<kbd>Enter</kbd> on a branch lists what can be done with it. Type to narrow the list, and press
<kbd>Esc</kbd> to return to the branches.

- **New Branch from**, **Compare with** the current branch, **Show Diff with Working Tree**.
- **Merge** into the current branch, **Rebase** the current branch onto it.
- **Open TASK-123 in Browser** for the issue key in the branch name, found with the patterns from **Settings | Version
  Control | Issue Navigation**.
- On local branches: **Add to Favorites**, **Rename…**, **Delete**.

## Cleaning up

**Git | Clean Up Branches…** lists the local branches that are merged or *gone*, with checkboxes and the reason for each,
and deletes the checked ones. Recently checked out and favorite branches are listed but not checked. When the popup has
such branches, it offers the same dialog at the end of the list. A branch that points at the same commit as its base
branch is not counted as merged, so a branch created a minute ago is safe.

## Commit message prefix

Under **Settings | Version Control | Git Master**, set **Prefix** to a template such as `{id} `, `{id}: ` or `[{id}] `,
where `{id}` stands for the issue key in the branch name. A new commit message on `feature/TASK-123-login` then starts
with `TASK-123 `, and switching branches while writing swaps the prefix. The template is empty by default and is stored
in `.idea/gitMaster.xml`, so a team that keeps `.idea` in version control shares it. A Git `commit.template`, when set,
takes precedence.

## Configuration

To change the shortcut, search for **Switch Branch** in **Settings | Keymap**. Both actions are also in the **Git**
menu: **Switch Branch** and **Clean Up Branches…**.

## Requirements

- An IntelliJ Platform IDE on the 2026.2 or 2026.3 branch with the bundled Git plugin enabled. Remote development is
  not supported.

## License

[Apache License 2.0](LICENSE)
