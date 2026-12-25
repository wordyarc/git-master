# Changelog

The topmost section is published as the plugin's change notes.

## 1.*.*

## 1.1.0

- Searching lists a remote branch such as <code>origin/develop</code> even when a local <code>develop</code> exists; <kbd>Enter</kbd> checks out <code>develop</code> and moves it to the last fetched state without going to the network, asking first if that would drop local commits.
- Typing the name of a remote such as <code>origin/</code> narrows the list to the branches of that remote.

## 1.0.0

- Initial release.
- <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>&#96;</kbd>, or <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>&#96;</kbd> on macOS, opens a popup that lists local branches from the most recently checked out, with the previous branch selected; pressing it again closes the popup.
- Branches that were never checked out are listed by their last commit, newest first.
- Type to filter local and remote branches by name, with typo tolerance and keyboard-layout correction.
- <kbd>Enter</kbd> checks out the selected branch, and a remote branch is checked out as a new local branch.
- A name that matches no branch can be created from the current branch and checked out right away.
- A branch that is checked out in another worktree opens that worktree instead.
- Rows mark favorite branches and branches with incoming or outgoing commits, and show how long ago the branch was last committed to.
- The folders of a branch name are dimmed so that its last part stands out.
- Beyond the seven most recent branches, three or more local branches that share a folder such as <code>feature/</code> collapse into one folder row; <kbd>Enter</kbd> or <kbd>Right</kbd> lists the folder, <kbd>Esc</kbd> or <kbd>Left</kbd> returns to it, and the IDE's <b>Group By Directory</b> option switches the folders off.
- Typing a folder name such as <code>feature/</code> narrows the list to exactly that folder.
- Searching for the current branch shows it as a row marked <i>current</i> instead of reporting no matches.
- Rows and the header count the commits a branch is behind and ahead of its upstream, and mark a branch whose upstream was deleted as <i>gone</i>.
- The header says when the remote branches were last fetched, and the IDE's <b>Synchronize</b> shortcut fetches them without leaving the popup.
- A name that matches no branch offers <b>Fetch and search again</b> before creating a branch, unless the remote branches were fetched in the last ten minutes.
- <kbd>Shift</kbd>+<kbd>Enter</kbd> on a branch starts a new branch from it, with the folder already typed: <code>feature/</code> from <code>develop</code> and <code>hotfix/</code> from <code>master</code> in a git flow repository, the folder of the selected branch otherwise.
- Rows mark local branches already merged into <code>develop</code>, <code>master</code> or <code>main</code> as <i>merged</i>, and among branches never checked out, merged and gone ones come last.
- <b>Git | Clean Up Branches…</b>, also offered at the end of the popup's list, deletes merged and gone branches after showing them with checkboxes; recently checked out and favorite branches are listed but not selected.
- The footer names the last commit of the selected branch and its author, and rows mark branches that have stashes on them; checking out such a branch offers to unstash.
- <b>Settings | Version Control | Git Master</b> sets a commit message prefix such as <code>{id} </code>, empty by default and kept with the project in <code>.idea</code>, so that a new commit message on <code>feature/TASK-123-login</code> starts with <code>TASK-123 </code> and switching branches swaps the prefix of a message being written.
- <kbd>Alt</kbd>+<kbd>Enter</kbd> on a branch lists what else can be done with it: compare it with the current branch, show its diff with the working tree, merge it, rebase onto it, add it to favorites, rename it, delete it, or open the issue its name refers to.
