# A picture of their own in the profile

**Status**: Approved, 2027-01-02

## Why

The profile offers painted places and the pictures of the accounts somebody signs in with.
The game master asked to bring any picture, as in Axonia, and to choose which part of it is shown.

## Goals

- "Add your own" is the first choice under "Picture". Once there is one, it is "Your own", with buttons to replace and remove it.
- After a file is chosen, a dialog shows it in a fixed round frame. It is dragged into place, and a slider makes it larger. Keyboard and screen readers use sliders for the same.
- Saving keeps the picture and shows it at once.
- It stays when something else is chosen. Removing it while it is shown brings the initials back.
- Only the game master sees it, and it goes with the account.

## Not goals

- Moving the part that is shown later on. The original is not kept, so the file is chosen again.
- Turning, filters, or showing the picture to players.

## Approaches

- **Cut in the browser, kept in the database (chosen).** Only the chosen part is sent. It is small, there is one for each account, and foreign keys remove it.
- **Keep the original and a focal point, as Axonia does for its communities.** The part could be moved later, but a large original with its hidden data would be stored for a picture of 384 pixels.
- **A file in the bucket.** A file can be left over when its row is gone, and something has to clean up.

## How

- `identity.own_picture` holds one row for each account, and whether it is shown.
- `PUT /me/picture` takes a JPEG or PNG of at most 2 MB, redraws it as a square of at most 384 pixels and shows it. `DELETE /me/picture` removes it. Both answer `Me`.
- `Me` tells the id of their own picture even while something else is shown. `picture: "own"` in `PUT /me` shows it again.
- An older backend does not tell `ownPicture`, and then it is not offered.
- The rest is as in [ADR 029](../../adr/029-the-picture-of-a-sign-in-is-copied.md).
