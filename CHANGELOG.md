# Changelog

The topmost section is published as the plugin's change notes.

## 1.*.*

- Initial release.
- <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>`</kbd>, or <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>`</kbd> on macOS, opens a popup that lists local branches from the most recently checked out, with the previous branch selected; pressing it again closes the popup.
- Type to filter local and remote branches by name, with typo tolerance and keyboard-layout correction.
- <kbd>Enter</kbd> checks out the selected branch, and a remote branch is checked out as a new local branch.
- A name that matches no branch can be created from the current branch and checked out right away.
- A branch that is checked out in another worktree opens that worktree instead.
- Rows mark favorite branches and branches with incoming or outgoing commits.
