# Session XI

Session XI helps football coaches draw drills and plan training sessions on a laptop, then review them on a phone.

## Coach workflow

1. Create a coach account and open **My sessions**. Start a private session or import a previous `session-demo.json` with **Import JSON**.
2. Set the squad, mini-goals and optional time limit. Add drills, instructions and diagrams. Player limits and equipment requirements are under **Players & equipment**. Warnings allow you to keep working on a draft.
3. Save and use **Preview** for the pitch-side view. The library supports search, editing, duplication and deletion.
4. **Publish** lists a session in **Discover** and creates a link that anyone on the same installation can open. Saving edits updates the published version. **Unpublish** makes the session private again.
5. From a saved preview, use **Copy drill** to add an independent copy to a new or existing session. Save the destination to keep the copy. The original coach's credit stays with the saved copy even if the original disappears.

See [development instructions](docs/development.md) for local setup and tests.

## On the pitch

- The editor saves encrypted recovery drafts in this browser. Open **My sessions** to restore or discard one. Only an explicit save updates the server or changes a published plan.
- In the diagram editor, choose **Copy as next step**, move the players and add a step note. Each step has independent markers and arrows.
- Open a saved preview and select **Save to My drills**. Search the private library by name, phase, coaching notes or author. Start a session from a drill or insert it in an existing session.
- In **Preview**, choose **Export PDF** and then **Download PDF** for a printable session with all diagram steps. **Live timer** advances through drills automatically. Pause, skip or reset as needed. Closing the page ends the timer.
- In **Account**, save an offline pack before leaving for the pitch. Use a separate passphrase and test **Offline** on the same device and browser. The pack holds up to 20 read-only sessions. Replace it after editing a plan. Signing out leaves encrypted snapshots on the device. Remove them in **Account** when you no longer need them.
- Generate a one-time recovery code in **Account** and store it privately. The sign-in screen accepts that code to reset a lost password. Resetting the password ends all online logins. There is no email recovery.
