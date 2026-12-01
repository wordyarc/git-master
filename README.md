<h1 align="center">Git Master</h1>

<p align="center">
  Switch Git branches from a compact keyboard-driven popup.
</p>

---

Git Master is an IntelliJ Platform plugin for switching branches without walking through the VCS menus.

Press <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>`</kbd> (<kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>`</kbd> on macOS). Local
branches are listed from the most recently checked out, and the branch you were on before the current one is already
selected, so <kbd>Enter</kbd> switches back to it. Type to filter local and remote branches by name. Search tolerates
common typos and supports keyboard-layout correction.

## Shortcuts

| Key                                                                  | Action                                    |
|----------------------------------------------------------------------|-------------------------------------------|
| <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>`</kbd>                          | Open or close the popup                   |
| Type                                                                 | Filter local and remote branches by name  |
| <kbd>Up</kbd> / <kbd>Down</kbd>                                      | Move the selection                        |
| <kbd>Page Up</kbd> / <kbd>Page Down</kbd>                            | Move the selection by a page              |
| <kbd>Enter</kbd> or a click                                          | Check out the selected branch             |
| <kbd>Esc</kbd>                                                       | Clear the search, then close the popup    |

On macOS, the default shortcut is <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>`</kbd>.

What <kbd>Enter</kbd> does depends on the selected row:

- A local branch is checked out.
- A remote branch is checked out as a new local branch.
- A name that matches no branch is created from the current branch and checked out.
- A branch that is checked out in another worktree opens that worktree instead.

Checkouts go through the IDE's own Git integration, so Smart Checkout, notifications and rollback work as they do for
the built-in Branches popup. In a project with several repositories the popup works on the repository shown in the
toolbar's branch widget, and follows the **Execute Branch Operations on All Roots** setting.

## Configuration

The shortcut can be changed under **Settings | Keymap** by searching for **Switch Branch**. The action is also available
from the **Git** menu.

## Requirements

- IntelliJ Platform IDE version 2026.2 or 2026.3 with the bundled Git plugin enabled.

## License

[Apache License 2.0](LICENSE)
