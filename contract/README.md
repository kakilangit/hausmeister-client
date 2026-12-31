# The client interface

What a client of the dashboard may rely on: version 1. [`openapi.json`](openapi.json) is the contract: the routes, the
token, the refusals and every type. A client that cannot read this repository keeps a copy of it. It is generated from the
routes in `crates/adapter-web` and the types in `crates/interface`, never edited by hand; after a change there, write it
again with `cargo test -p hausmeister-adapter-web -- --ignored write_the_document`. This page says what the document
cannot.

## Token

`hausmeister web link` prints the address of the dashboard with the token after `#`, up to a `~` when there is one. A
client keeps the token and sends it with every request as `Authorization: Bearer <token>`. The address and the token are secrets. Removing
`secrets/web-token` of the state folder and restarting the daemon revokes every client.

A link `<url>/#<token>~<digest>` is that of a machine serving its local network with its own certificate. `<digest>` is
the SHA-256 of that certificate (DER), 64 lowercase hex characters. No authority signed the certificate, so a client that
is not a browser pins it: it keeps the digest with the address, takes a TLS connection only when the served certificate
has that digest, and takes no other. A link without `~` is verified as any https address is.

## Refusals

A method that a path does not take is answered with `405`. A refusal's body is plain text for a person; a client decides
on the status. A failed read is never an empty list. `older` counts rows left out as stale, and `warnings` says what may
be missing.

## Pairing

`hausmeister web pair <name>` prints a code. A client makes a P-256 key pair, keeps the private key and sends the code
with the public key.

`key` is the uncompressed point as 130 lowercase hex characters: `04`, then X, then Y. The case of the code, spaces and
`-` do not matter.

A `POST` carries the token, `Content-Type: application/json` and `Origin`. A browser sends the page's own `Origin`; a
client that is not a browser sends `Origin: https://<the machine's name>`, the name in the address it was given.

A code pairs one device and waits 5 minutes. The fifth wrong code ends it. A wrong, used or expired code and no waiting
code answer alike with `403`: ask the owner for a new one.

## Commands

A paired device may approve a plan, ask for changes to one, deny one, give an idea and order the build queue, and nothing else. It reads what the
command is about, takes a `Challenge`, signs, and sends a `Command`:

| `action` | `target` | `digest` | `text` | Does |
|---|---|---|---|---|
| `approve` | plan id | the `digest` of the `Plan` the owner was shown | empty | approves that revision |
| `changes` | plan id | the same | what to change | sends the plan back with the text |
| `deny` | plan id | the same | why | denies the plan with that reason |
| `idea` | a project of `/api/v1/projects` | `-` | the idea | starts the planner on a new plan |
| `first` | plan id | `-` | empty | puts the plan first in the build queue |
| `hold` | plan id | `-` | empty | keeps autobuild from starting it |
| `release` | plan id | `-` | empty | ends the hold |

`GET /api/v1/queue` gives the plans of epics that are not done, in the order they would start, with `waits` saying why
one does not start now. `first` and `hold` of a plan that is not listed, done or denied are answered with `409`, as is a
65th plan in a list.

`text` is UTF-8 of at most 16 KiB; for `changes`, `deny` and `idea` it is not empty, nor only white space. `nonce` and `expires`
are the challenge's. The signed message is eight lines, each ended by `\n`:

```
hausmeister-command-v1
<device>
<action>
<target>
<digest>
<nonce>
<expires, in decimal>
<sha256 of the text's bytes, as lowercase hex>
```

`signature` is ECDSA P-256 with SHA-256 over those UTF-8 bytes, as 128 lowercase hex characters: r, then s, the form
`WebCrypto` gives. A DER signature is not taken.

A challenge lasts 120 seconds and is good for one command: it is spent by the first command that names it, whether
that one is carried out or not. 32 wait at once, the oldest is dropped, and a restart voids them all. So a command is
never sent again as it is: take a new challenge and sign again.

A client never resends an idea by itself: a second send starts a second planner. After a `504`, or no answer, it asks
the owner, who looks at `/api/v1/items` first.

A command from a device that is not paired, or was revoked, is answered with `410`: forget the key and pair again.

A plan that changed since it was read, and whatever the daemon refuses, is answered with `409`. Pairing and commands are
the only writes.

The dashboard's plan view, in a paired browser, offers to approve a plan, to ask for changes or to deny it when the plan
is not approved, not `done` and not an epic. A denial takes its reason from the box of the changes. It signs the `digest` of the document on screen and never reads another one first.

## Plan document

`GET /api/v1/plans/{id}/document` is one plan ready to be shown: its header, `tasks`, and `sections`, each as `markdown`
and as `html` that runs nothing and loads nothing (raw HTML is words, only `https://` links are links, an image is its
alt text). `missing` names the required sections the file lacks. Text before the first section is in no section, and each
section's `html` is made of that section alone: `text` is the whole file, what the `digest` and an approval cover, so a
client lets the owner read it. A command about the plan names this `digest`, as it names that of a `Plan`.

## Plan text

`text` and `checked` are raw strings, and agents write parts of them: a client makes control and direction characters
visible before it shows them, in these and in `title`, `tasks` and `sections` (`html` included). `digest` is the revision digest of `text` that an approval names, not the sha256 of its
bytes: a client signs it as given.

A hidden character is shown as `<U+XXXX>`, its code point as at least four upper-case hex digits. Hidden are:

- any control character except `\n` and `\t`;
- U+00AD, U+061C, U+180E and U+FEFF;
- U+200B–U+200F, U+2028–U+202E, U+2060–U+2064, U+2066–U+206F, U+FFF9–U+FFFB and U+E0000–U+E007F.

[`vectors.json`](vectors.json) is part of the contract. `message` gives the signed message of one command of each
`action`: a client builds `expected` from the other fields. `visible` gives what a client shows (`expected`) for a
string (`text`).

## Item ids

An `id` names the thing an item is about:

| Item | `id` | `plan` |
|---|---|---|
| about a plan | `plan:<plan id>` | the plan id |
| a running or queued run | `run:<run id>` | the plan id when the plan is known, else null |
| a release pull request | `release:<project>:<repository>:<number>` | null |
| a deployment | `deploy:<digest>` | null |
| an unreadable plan file | `file:<file name>` | null |

`<repository>` is the name of the checkout's folder. A plan with two needs, such as a review and a failed run, gives two
items with one `id`. In `needs` the pair of `id` and `kind` is unique: key on it.

## Repositories

`project` is the project an item belongs to. `repos` lists the repositories of the plan it is about; it is absent when
the plan names none, when the item is not about a plan, and in a notice. A `merge-release` item is the exception: its
`repos` is the one repository of the release, by the name of the checkout's folder. A client shows `project / repo, repo`.

## Release lines

`lines` names the release lines a release pull request releases, such as `android` and `ios`: what a merge of it
publishes. It is absent on every other item, when the repository declares no line, and when they are not known; then a
warning in `warnings` says why. `detail` names them too.

## What happened

`recent` lists what happened in the last 24 hours, newest first, at most 30 items, one per `id`: the newest wins.

| `kind` | `what` | `id` |
|---|---|---|
| `merged` | `Done and merged` | `plan:<plan id>` |
| `pull-opened` | `Pull request opened` | `plan:<plan id>` |
| `built` | `Build finished` | `plan:<plan id>` |
| `blocked` | `Blocked` | `plan:<plan id>` |
| `deployed` | `Deployed` | `deploy:<digest>` |
| `failed` | `Deployment failed` | `deploy:<digest>` |

`since` is when it happened, except for a deployment, where it is when the deployment was asked for: one asked for more
than 24 hours ago is left out, however late it ended. `title` is the plan's title, or the repository of a deployment.
Something about a plan that is no longer listed is left out, and so is a plan marked done by hand: the ledger holds no
event of it. When `recent` cannot be read it is empty and `warnings` says so.

## Notices

The `[notify]` program reads one notice as JSON on stdin:

```json
{"kind":"blocked","subject":"01HXB0A1K3M9Q5T2V8B4N6C1DE","name":"Add a flag",
 "item":{"id":"plan:01HXB0A1K3M9Q5T2V8B4N6C1DE","kind":"blocked","what":"Blocked","title":"Add a flag","project":"play",
         "detail":"","since":null,"url":null,"plan":"01HXB0A1K3M9Q5T2V8B4N6C1DE"},
 "open":"https://machine.example/?item=plan:01HXB0A1K3M9Q5T2V8B4N6C1DE"}
```

`item` is an `Item` with the ids above; `detail` is empty and `since` and `url` are null. A lost run is told about its
plan, or as `run:<run id>` when the plan is not known. A word with nothing to act on has the kind `notice`. `name` and
`open` are left out when there is none. `open` carries no token: a client uses the one it already holds.

## Versions

A field or a kind may be added within version 1, so a client ignores a field it does not know and shows a kind it does
not know from `what` and `title`. Removing or changing a field or a kind needs a new version and a new path.
