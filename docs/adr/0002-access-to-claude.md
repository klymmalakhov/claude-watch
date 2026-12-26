# 2. How the app will reach Claude

26 December 2026. Not built yet.

## Context

I need two things: a spoken answer during the call, and a note that I can open in the Claude app later.

| Option | Gives | Limits |
| :- | :- | :- |
| **Claude API** | An answer during the call, a chat with memory | The chat lives in this app and is not in the chat list of Claude |
| **[Claude Code routine](https://platform.claude.com/docs/en/api/claude-code/routines-fire) started over HTTP** | A session that opens in the Claude app | No answer comes back, 30 runs an hour, research preview |
| Voice mode of the Claude app | Nothing to write | Has to be started on the phone |

I found no documented way to write into an ordinary claude.ai chat from another app.

## Decision

The API for conversations, a routine for notes.

## Consequences

- The API key is on the phone. It is stored encrypted and never logged.
- The format of the routine request can change, so it stays in one class. The phone keeps a copy of every note.

## Revisit when

There is an official way to write into Claude chats.
