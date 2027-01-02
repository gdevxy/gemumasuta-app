# 030 - The cut of an own picture is made in the browser

**Status**: Accepted, 2027-01-02

## Context
A game master can bring a picture of their own for the profile, and says which part of it is shown.
Either the original is kept together with that place, or only the part itself.

## Decision
- The browser cuts the part out and sends nothing else. The server draws it anew as a square of at most 384 pixels, as in [029](029-the-picture-of-a-sign-in-is-copied.md), so that nothing hidden in a file is ever kept.
- There is one for each account, in the database, in a table of its own. It goes with the account, and a new one takes the place of the old one. Nothing can be left over.
- It stays when something else is shown. The same row says whether it is shown, and then it goes before the picture of a sign-in.
- Only the game master it belongs to can open it.

## Consequences
- Whoever wants another part of the same picture chooses the file again.
- A server that is set back to a version from before this shows the initials instead. The pictures are still there when the newer version returns.
