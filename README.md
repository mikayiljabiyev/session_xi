# Session XI

Session XI helps football coaches draw drills and plan training sessions on a laptop, then review them on a phone.

## Coach workflow

1. Create a coach account and open **My sessions**. Start a private session or import a previous `session-demo.json` with **Import JSON**.
2. Set the squad, mini-goals and optional time limit. Add drills, instructions and diagrams. Player limits and equipment requirements are under **Players & equipment**. Warnings allow you to keep working on a draft.
3. Save and use **Preview** for the pitch-side view. The library supports search, editing, duplication and deletion.
4. **Publish** lists a session in **Discover** and creates a link that anyone on the same installation can open. Saving edits updates the published version. **Unpublish** makes the session private again.
5. From a saved preview, use **Copy drill** to add an independent copy to a new or existing session. Save the destination to keep the copy. The original coach's credit stays with the saved copy even if the original disappears.

See [development instructions](docs/development.md) for local setup and tests. The [release guide](docs/release.md) covers browser checks, local HTTPS, hosting and recovery.

## Planning and recovery

- Drag the handles in **Session timeline** to reorder drills, or focus a handle and use the up and down arrow keys. Select a segment to jump to its drill.
- The editor saves encrypted recovery drafts on your device and syncs them to your account when connected. Check the save status before closing the browser. In **My sessions**, restore or discard a draft. Sign in to the same server on another device to access synced drafts. An explicit session save is required to update a published plan.
- **Version history** keeps up to 30 earlier versions of each session. **My sessions → Recycle bin** holds removed sessions until permanent deletion. Restoring a version or a removed session makes it private. Publish again to share it.
- In **Teams**, create a squad, add players and open an attendance sheet for a saved session and date. Choose Present, Late, Absent or Excused and select **Save team**. Archiving players retains their previous attendance. Publishing a session does not include the roster or attendance.

## On the pitch

- Choose **Fullscreen** to expand the pitch. To reposition a marker without dragging, choose **Select**, tap a marker, choose **Move by tap** and tap its destination. Zoom and pan, number players, place goals and annotations, or mark a training zone by selecting opposite corners.
- In the diagram editor, choose **Copy as next step**, move the players and add a step note. Use **Play steps** to animate matching markers between steps. Select a playback speed or advance manually.
- Open a saved preview and select **Save to My drills**. Search the private library by name, phase, coaching notes or author. Start a session from a drill or insert it in an existing session.
- In **Preview**, choose **Export PDF** and then **Download PDF** for a printable session with all diagram steps. **Live timer** advances through drills automatically. Pause, skip or reset as needed. Closing the page ends the timer.
- In **Account**, save an offline pack before leaving for the pitch. Use a separate passphrase and test **Offline** on the same device and browser. The pack holds up to 20 read-only sessions. Replace it after editing a plan. Signing out leaves encrypted snapshots on the device. Remove them in **Account** when you no longer need them.
- Generate a one-time recovery code in **Account** and store it privately. The sign-in screen accepts that code to reset a lost password. Resetting the password ends all online logins. There is no email recovery.
