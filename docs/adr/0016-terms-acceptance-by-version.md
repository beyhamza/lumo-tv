# ADR 0016 — Acceptance of the terms of use, by version (S16B-09)

- **Date** : 2026-11-01
- **Status** : Proposed (to be accepted by Hamza)
- **Deciders** : Tech Lead (proposes), Hamza (accepts; decided §2 and §3 himself on 2026-11-01)
- **Supersedes** : none. Lifts the "No record of who accepted which version" consequence of
  ADR 0015, which otherwise stands.

## Context

ADR 0015 made the legal documents versioned and immutable, and left acceptance out: registering only
linked the pages, and publishing a version triggered nothing. Two questions follow: what do we keep
as a record, and what happens to an account when new terms come out.

## Decision

### 1. One row per account and version, and nothing else

`legal_acceptance (user_id, version_id, accepted_at)`, primary key on the pair. Accepting twice keeps
the first date. No address and no device: the record needs to say who and when, and storing more
would need its own justification in the privacy policy.

Only `TERMS_OF_USE` is accepted. A privacy policy is information, not an agreement, and the terms of
sale have no purchase to attach to while the product is free.

### 2. A banner, never a block

An account that has not accepted is invited, and everything keeps working. Hamza's decision: playback
is not interrupted over a legal text. `GET /me/terms-acceptance` reports the state and no other
endpoint reads it, so there is no refusal to teach to three clients and no television left on a
generic error by an update it has not received.

### 3. Publishing decides whether a version asks for acceptance

Hamza's decision: most new versions are corrections, reformulations or a change of company details,
and those must not ask anyone anything. So a version carries `requires_acceptance`, chosen by the
administrator at publication and fixed with the rest of the row. Off by default.

An account is invited when terms are in force and either:

- it has **never accepted any version**, whatever the flags say; or
- the latest version it accepted is **older than the latest version published with the flag**.

The first clause is ours, not a consequence of the flag. An account that never agreed to anything has
not been excused by a correction. It covers accounts older than this feature, a first Google sign-in,
and clients older than the registration field. In practice the first publication of the terms invites
every existing account, ticked or not.

The second clause looks at the latest *flagged* version and not at the one in force, so that a
correction published after a flagged version does not cancel the invitation. What the person then
accepts is always the text in force, which covers everything before it.

### 4. An acceptance names the version that was read

Both `POST /me/terms-acceptance` and `RegisterRequest.accepted_terms_version_id` carry a version id,
and anything other than the version in force answers `409 LEGAL_VERSION_NOT_CURRENT`. A boolean
"accepted" would record agreement to a text published after the page was loaded. At registration the
check comes before the password is hashed and the email looked up, so it says nothing about the
address.

### 5. The registration field is optional

Without it the account is created and invited afterwards. Refusing would break every installed
Android client on the day terms are first published. The web form requires the box and its Server
Action checks it again; a client that skips it gets no recorded acceptance, which is the honest
outcome.

### 6. Deleting an account deletes its acceptances

`ON DELETE CASCADE`, as for everything else the account owns (ADR 0014). A version stays
`ON DELETE RESTRICT`: only drafts are deletable, and nobody can accept a draft.

## Consequences

- `/register` becomes dynamic. A prerendered form would carry the version in force at build time, or
  no box at all when the build had no API. Registration has no SEO value, and the marketing zone is
  not affected.
- **Android mobile** asks at registration and shows the banner. **Android TV creates no account** and
  shows nothing: an account invited while using only the television stays invited until it opens the
  phone application or the website.
- The invitation has no deadline, and an account may never accept. That is what "never a block" costs.
- No proof survives the account: once deleted, nothing shows that it accepted. To revisit if legal
  requires keeping it.

## Revisit if

Legal requires proof beyond the life of the account, or requires access to stop until new terms are
accepted; the terms of sale start applying to a real purchase.
