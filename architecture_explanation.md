# Nostr Messaging App — Architecture Deep Dive

## 1. Identity System

Your identity is a **secp256k1 key pair** (same cryptography as Bitcoin).

```mermaid
flowchart LR
    A[First Launch] --> B[PreferencesManager]
    B -->|"Key exists?"| C{Check SharedPreferences}
    C -->|No| D[Generate new KeyPair]
    C -->|Yes| E[Load existing private key]
    D --> F[Store in SharedPreferences]
    F --> G[NostrDataSource initialized]
    E --> G
```

- **Private key** → stored as hex in Android `SharedPreferences` (`nostr_prefs` → `private_key_hex`)
- **Public key** → derived from private key, serves as your unique identity (the "hex code" users share)
- **No server account** — your identity IS your key pair. Lose the private key = lose the identity.

> [!WARNING]
> The private key is stored in plain `SharedPreferences` without encryption. On rooted devices this is accessible. A production app would use Android Keystore.

---

## 2. Network Layer — Nostr Relays

The app does **NOT** have its own server. Instead, it connects to **3 public Nostr relays** simultaneously via WebSocket:

| Relay | URL |
|-------|-----|
| Damus | `wss://relay.damus.io` |
| nos.lol | `wss://nos.lol` |
| Nostr Band | `wss://relay.nostr.band` |

```mermaid
flowchart TB
    App[Your App] -->|WebSocket| R1[relay.damus.io]
    App -->|WebSocket| R2[nos.lol]
    App -->|WebSocket| R3[relay.nostr.band]
    
    R1 <-->|Events| Other1[Other Users]
    R2 <-->|Events| Other2[Other Users]
    R3 <-->|Events| Other3[Other Users]
```

### Why multiple relays?
- **Redundancy** — if one relay goes down, messages still arrive via the others
- **Delivery probability** — the recipient only needs to be subscribed to ONE of the same relays
- **Every outgoing event is sent to ALL connected relays** (`sendToAllRelays()`)

### Connection lifecycle:
1. `connect()` → creates OkHttp WebSocket connections to all 3 relays
2. On each successful connection → `subscribeAll()` sends filter subscriptions
3. On failure → **automatic reconnect** with exponential backoff (3s → 6s → 12s → ... → 30s max)
4. Ping interval: 30 seconds to keep connections alive

---

## 3. How Messages Are Delivered

### Private Messages (DMs) — NIP-04

Private messages use **Nostr kind 4** (NIP-04 encrypted DMs):

```mermaid
sequenceDiagram
    participant A as Sender App
    participant R as Relay(s)
    participant B as Receiver App
    
    A->>A: Encrypt content with NIP-04 (shared secret from sender privkey + receiver pubkey)
    A->>R: Publish kind:4 event (encrypted content + recipient "p" tag)
    R->>R: Store event
    B->>R: Subscribe with filter: {kinds:[4], #p:[myPubKey]}
    R->>B: Deliver matching events
    B->>B: Decrypt with NIP-04 (shared secret from receiver privkey + sender pubkey)
```

**Encryption:** NIP-04 uses AES-256-CBC encryption with a shared secret derived via ECDH (Elliptic Curve Diffie-Hellman) between the sender's private key and the receiver's public key.

### Message format inside the encrypted payload:

The app uses **prefix-based multiplexing** — a single DM channel carries multiple types of data:

| Prefix | Format | Purpose |
|--------|--------|---------|
| `REQ:` | `REQ:username` | Contact request |
| `ACC:` | `ACC:username` | Contact acceptance |
| `MSG:` | `MSG:username:content` | Chat message with sender name |
| `GINV:` | `GINV:groupId:groupName` | Group invite |
| `GACC:` | `GACC:groupId` | Group invite acceptance |
| *(none)* | plain text | Legacy/fallback message |

### Global Chat — Kind 20001 (Ephemeral)

Global chat uses **custom event kind 20001** (ephemeral range 20000-29999):
- **NOT encrypted** — content is plain text
- Tagged with `["c", "nostr-messaging-app"]` so only this app's users see them
- Visible to any user of this app, invisible to other Nostr clients

### Group Chat — Kind 20002 (Ephemeral)

Group messages use **custom event kind 20002**:
- **NOT encrypted** — content is JSON `{"text": "...", "senderName": "..."}`
- Tagged with `["c", "nostr-messaging-app"]` AND `["group", "groupId"]`
- Any user knowing the `groupId` can read them (no per-group encryption)

> [!CAUTION]
> Global chat and group chat messages are **NOT encrypted**. They are public events on the relay, protected only by the custom `kind` number and app tag which other Nostr clients simply ignore. Anyone who writes a custom client filtering for kind 20001/20002 could read them.

---

## 4. Where Are Offline Messages Stored?

This is the key question. The answer is: **on the relays**.

```mermaid
flowchart LR
    subgraph "User A sends while B is offline"
        A[User A] -->|Publish event| Relay[(Relay Storage)]
    end
    
    subgraph "Later, User B comes online"
        Relay -->|"REQ filter: last 100 DMs"| B[User B]
    end
```

### The flow when a user is offline:

1. **Sender** publishes the encrypted DM event to all 3 relays
2. **Relays store the event** in their own databases (each relay has its own storage policy)
3. **Receiver comes online** → connects to relays → sends subscription filter:
   ```json
   {"kinds": [4], "limit": 100, "#p": ["receiver_pubkey"]}
   ```
4. **Relay responds** with all stored events matching that filter
5. **App decrypts** and saves them to the local Room database

### How long do relays keep messages?

This depends entirely on each relay's retention policy:

| Relay | Typical Retention |
|-------|-------------------|
| relay.damus.io | Several weeks to months |
| nos.lol | Weeks to months |
| relay.nostr.band | Months (also an indexer) |

> [!IMPORTANT]
> **You do NOT control how long relays keep your messages.** Relays are third-party servers run by volunteers/companies. They can purge old events at any time. If all 3 relays delete an event before the recipient comes online, that message is **permanently lost**. The app requests the last 100 events per subscription — older messages may not be fetched.

### Event Deduplication

Since the app connects to 3 relays, the same event may arrive 3 times. The app maintains a `ConcurrentHashMap` of processed event IDs (capped at 5000) to discard duplicates.

---

## 5. Local Storage — Room Database

Once messages arrive, they're persisted locally in a **Room (SQLite) database** (`nostr_chat_database`):

```mermaid
erDiagram
    MessageEntity {
        string id PK
        string content
        boolean isMe
        long timestamp
        string chatPubKeyHex
    }
    ContactEntity {
        string pubKeyHex PK
        string name
        boolean isApproved
        boolean isPending
    }
    ContactRequestEntity {
        string fromPubKeyHex PK
        string name
        long timestamp
        string status
    }
    UserProfileEntity {
        string pubKeyHex PK
        string username
    }
    GroupEntity {
        string groupId PK
        string name
        string creatorPubKeyHex
    }
    GroupMemberEntity {
        string id PK
        string groupId
        string pubKeyHex
    }
    GroupMessageEntity {
        string id PK
        string groupId
        string content
        string senderPubKeyHex
        string senderName
        long timestamp
    }
    GlobalChatMessageEntity {
        string id PK
        string content
        string senderPubKeyHex
        long timestamp
    }
```

This means:
- **Messages you've already received are available offline** from your local database
- The app doesn't re-download messages you already have (matched by event `id`)
- However, the `limit: 100` in subscription filters means only the last 100 DMs are fetched on reconnect

---

## 6. Contact Management Flow

```mermaid
sequenceDiagram
    participant A as User A
    participant R as Relay
    participant B as User B
    
    A->>A: addContact(B's hex) → save ContactEntity(isPending=true, isApproved=false)
    A->>R: Send encrypted DM "REQ:username" to B
    R->>B: Deliver DM
    B->>B: Show in Contact Requests screen
    B->>B: acceptContactRequest() → save ContactEntity(isApproved=true)
    B->>R: Send encrypted DM "ACC:username" to A
    R->>A: Deliver acceptance
    A->>A: observeContactAcceptances() → approveContact()
    Note over A,B: Both sides now have isApproved=true, chat is active
```

**Mutual add shortcut:** If A sends a request to B, and B independently sends a request to A, the app detects the existing pending outgoing contact and auto-approves on both sides.

---

## 7. Username System

Usernames use **custom event kind 30078** (parameterized replaceable):
- Tagged with `["d", "nostr-messaging-app-profile"]` and `["c", "nostr-messaging-app"]`
- Content: `{"username": "chosen_name"}`
- Being kind 30078 (replaceable), only the latest event is kept by relays — so username changes overwrite the old one
- The app polls profiles every 10 seconds for all contacts
- This is **app-exclusive** — it doesn't affect your profile in other Nostr clients

---

## 8. Summary: Data Flow Overview

```mermaid
flowchart TB
    subgraph "Local Device"
        UI[Compose UI]
        VM[ChatViewModel]
        Repo[MessageRepository]
        DB[(Room Database)]
    end
    
    subgraph "Network"
        NDS[NostrDataSource]
        WS1[WebSocket 1]
        WS2[WebSocket 2]
        WS3[WebSocket 3]
    end
    
    subgraph "Internet"
        R1[relay.damus.io]
        R2[nos.lol]
        R3[relay.nostr.band]
    end
    
    UI <--> VM
    VM <--> Repo
    Repo <--> DB
    Repo <--> NDS
    NDS <--> WS1
    NDS <--> WS2
    NDS <--> WS3
    WS1 <--> R1
    WS2 <--> R2
    WS3 <--> R3
```

### Key architectural decisions:
1. **No custom backend** — relies entirely on public Nostr relay infrastructure
2. **NIP-04 encryption** for DMs — end-to-end encrypted, relays can't read content
3. **Custom event kinds** for app-exclusive features (global chat, groups, usernames)
4. **Offline message delivery** depends on relay storage retention — not guaranteed
5. **Local Room database** for fast offline access to previously received messages
6. **Singleton NostrDataSource** shared across all ViewModels to maintain one WebSocket connection set
