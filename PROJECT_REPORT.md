# BorrowBuddy (`BorrowBox`) — Complete Project Report

## 1. Introduction

**BorrowBuddy** (Eclipse project name: **BorrowBox**, Java package root: `borrowbox`) is a pure Java SE 17 + Swing campus borrow-and-lend desktop application designed for university students. It enables students to lend academic gear—books, scientific calculators, lab equipment, and drawing tools—either for free or for daily rent in Bangladeshi Taka (`Tk`), while keeping every payment, deposit, escrow hold, late fine, and peer rating self-contained inside the application.

### Core Objectives
- **Peer-to-peer campus sharing:** Let students act as both borrowers and lenders from a single account.
- **Sustainable platform revenue:** Posting items is **free**. When a return is confirmed, BorrowBuddy deducts a **10% platform fee** (rounded down) from the owner's rent earnings as a `PLATFORM_FEE` transaction; this is the platform's sole income. Free items, late fines, and deposits earn **Tk 0** platform fee.
- **Safe escrow & non-blocking returns:** Rent is held in the borrower's wallet upon approval. Borrowers can **always** submit a return even with a low balance; on confirmation, held rent settles (with 10% fee), as much of the late fine as the borrower's available balance covers is paid, and any shortfall is saved as an **unpaid due** that blocks future borrows and is auto-paid oldest-first on the next top up.
- **Easy meeting & privacy:** Registration requires an 11-digit phone number; borrow requests require a pickup spot (plus an optional message) shown to the owner; counterparty phone numbers are visible **only** to the borrower and owner of an approved, unfinished loan (`BORROWED` or `RETURN_PENDING`).
- **Stuck-return protection:** If an owner leaves a `RETURN_PENDING` loan unconfirmed for **2 days**, Admin can confirm it from the **Requests** page using the exact same settlement rules.
- **Zero external dependencies:** Built purely with Java SE 17, Swing, `ArrayList`, SHA-256 hashing (`MessageDigest`), and atomic Java Object Serialization (`data/borrowbox.dat`), ready to import and run directly in Eclipse IDE.
- **Real OOP design:** Demonstrate genuine encapsulation, inheritance, polymorphism (including method overloading), and abstraction without decorative wrappers or `instanceof` chains for item logic.

---

## 2. Technology Stack & Constraints

| Aspect | Specification |
| :--- | :--- |
| **Language & Runtime** | Java SE 17 (`--release 17`, UTF-8 source encoding, no `module-info.java`) |
| **GUI Framework** | Java Swing (`javax.swing`, `java.awt`), custom `Theme`, no GUI builder files |
| **Build / IDE** | Eclipse IDE Java project (`.project`, `.classpath`, `.settings/`), no Maven/Gradle |
| **Collections** | `java.util.ArrayList` for all in-memory entity collections |
| **Persistence** | Java Serialization to `data/borrowbox.dat` (atomic `.tmp` write + replace) |
| **Security** | SHA-256 password hashing (64-char hex digest); no plaintext passwords stored; phone numbers visible only to borrower/owner of an active approved loan |
| **Currency** | Displayed as `Tk`, stored as `int` |
| **External Libraries** | None (0 external `.jar` files) |
| **Codebase Size** | **56 `.java` files** across **8 packages** |

---

## 3. Architecture & Package Structure

BorrowBuddy follows a strict 4-layer architecture: **UI (`borrowbox.ui`) → Services (`borrowbox.service`) → Data (`borrowbox.data`) → Domain Model (`borrowbox.model`)**, supported by `borrowbox.contract` and `borrowbox.exception`. UI classes never touch `FileStorage` or mutate `DataStore` lists directly.

```mermaid
flowchart TD
    Main["borrowbox.Main (EDT)"] --> UI["borrowbox.ui (Frames, Panels, Dialogs, Theme)"]
    UI --> Services["borrowbox.service (Auth, Item, Borrow, Wallet, Rating)"]
    Services --> Contracts["borrowbox.contract (Rateable, Searchable)"]
    Services --> Model["borrowbox.model (User, Item, BorrowRequest, Rating, Transaction, Enums)"]
    Services --> Data["borrowbox.data (DataStore, FileStorage, SampleData)"]
    Services --> Exceptions["borrowbox.exception (BorrowBoxException Hierarchy)"]
    Data --> Disk["data/borrowbox.dat (Atomic Serialization)"]
```

### Project Folder Layout (`BorrowBuddy/`)

| Path | Count | Contents |
| :--- | :---: | :--- |
| `.project`, `.classpath`, `.settings/` | 4 config files | Eclipse Java nature, `src`/`bin`, `JavaSE-17`, UTF-8 encoding |
| `src/borrowbox/` | 1 | `Main.java` (EDT entry point, storage boot, corruption warning dialog) |
| `src/borrowbox/model/` | 16 | `User`, `Student`, `Admin`, `Item`, `Book`, `Calculator`, `LabEquipment`, `DrawingTool`, `BorrowRequest`, `Rating`, `Transaction`, `ItemCategory`, `ItemCondition`, `ItemStatus`, `RequestStatus`, `TransactionType` |
| `src/borrowbox/contract/` | 2 | `Rateable`, `Searchable` |
| `src/borrowbox/exception/` | 6 | `BorrowBoxException` (base), `ValidationException`, `AuthenticationException`, `InsufficientBalanceException`, `BusinessRuleException`, `StorageException` |
| `src/borrowbox/data/` | 3 | `DataStore`, `FileStorage`, `SampleData` |
| `src/borrowbox/service/` | 5 | `AuthService`, `ItemService`, `BorrowService`, `WalletService`, `RatingService` |
| `src/borrowbox/ui/` | 22 | `Theme`, `Refreshable`, `AppContext`, `LoginFrame`, `MainFrame`, 7 Student panels, 5 Admin panels, 5 modal dialogs |
| `src/borrowbox/test/` | 1 | `ServiceCheck` (16 standalone `PASS`/`FAIL` verification checks, no JUnit) |
| `bin/` | Compiled output | Compiled Java 17 `.class` files |
| `PROJECT_REPORT.md` | 1 | This consolidated report |

---

## 4. Roles & Permissions

| Capability | Student | Admin (`admin`) |
| :--- | :---: | :---: |
| Register / Log in / Log out | Yes (with 11-digit phone) | Log in / Log out only |
| Manage wallet & simple `Top Up` | Yes (`Tk 1` to `Tk 100000`) | No |
| Publish new item post (**free**) | Yes | No |
| Edit / Unlist / Relist own non-borrowed item | Yes | No (can remove inappropriate listings) |
| Browse, search, filter items & view owner rating | Yes | Views all items in Admin panel |
| Request (pickup spot + optional msg), cancel, return, approve, reject, confirm return | Yes | Can confirm stuck `RETURN_PENDING` after 2 days |
| Rate counterparty once after `RETURNED` | Yes | No |
| View platform income (`PLATFORM_FEE` only) | No | Yes |
| View all students, items, requests, transactions | No | Yes |
| Remove inappropriate non-borrowed listing | No | Yes (marks `UNLISTED`, rejects pending requests) |

---

## 5. Business Rules

### 5.1 Accounts & Wallet
- Registration requires non-blank full name, unique student ID (case-insensitive check; `admin` is reserved; no spaces), **11-digit phone number** (`\d{11}`), and password of at least 4 characters.
- Passwords are stored exclusively as lowercase SHA-256 hex digests (`User.hashPassword`).
- Every new student starts with **`Tk 0`** (`balance = 0`, `heldAmount = 0`, `totalEarned = 0`, `totalSpent = 0`).
- **Simple Top Up:** Single modal dialog with an amount field, **`Top Up`** button, and **`Demo only, no real money`** label. Accepts whole numbers from **`Tk 1` to `Tk 100000`**, adds money immediately, records a `DEPOSIT` (`DP-####`), automatically pays any unpaid dues **oldest-first** (`FINE_PAID` / `FINE_RECEIVED` with ref `DUE-REQ-###`), and informs the borrower how much was paid toward dues. No withdrawals, mobile number, verification code, or preset steps.
- **Escrow math:** `available = balance - heldAmount`. Held money stays inside `balance` but **cannot** be used for new borrow requests or other loans.
- Neither `balance` nor `available` can ever go negative.
- **Wallet metrics shown:** `Balance`, `Held Amount`, `Available`, `Total Earned` (`RENT_RECEIVED + FINE_RECEIVED`), `Total Spent` (`PLATFORM_FEE + RENT_PAID + FINE_PAID`), and `Unpaid Due`.
- **Platform income rule:** Only `PLATFORM_FEE` transactions (`rent / 10`, rounded down, taken from the owner's earnings on return confirmation) count as BorrowBox income. Free items, late fines, rent, and deposits are excluded.

### 5.2 Items (Free Posting)
- Publishing, editing, relisting, and returning items to `AVAILABLE` after a loan are all **free** (no posting fee).
- Required fields: `name`, `category`, `description`, `condition`, `dailyRent` (`>= 0`, `0` = free), `maxBorrowDays` (`>= 1`), `ownerId`, and one category-specific field (`Author`, `Model`, `Course Code`, or `Tool Type`).
- Owners can edit or unlist items only when `status != BORROWED`. Unlisting preserves history, hides the item from search, and rejects all `PENDING` requests for that item.
- Admin's **Remove Inappropriate Listing** follows the same rule: blocked when `BORROWED` or already `UNLISTED`, preserves history, and rejects pending requests.

### 5.3 Borrow Lifecycle, Non-Blocking Returns & Stuck Returns

```mermaid
stateDiagram-v2
    [*] --> PENDING : requestBorrow (pickupSpot req; blocks if unpaid due; avail >= rent)
    PENDING --> CANCELLED : cancelRequest (borrower)
    PENDING --> REJECTED : rejectRequest (owner) / competing approval / item unlisted
    PENDING --> BORROWED : approveRequest (blocks if unpaid due; holds rent; shares phones)
    BORROWED --> RETURN_PENDING : markReturned (never blocked; fixes lateDays & lateFine)
    RETURN_PENDING --> RETURNED : confirmReturn (owner anytime, or Admin after 2d; 10% fee; due if fine short)
    CANCELLED --> [*]
    REJECTED --> [*]
    RETURNED --> [*]
```

- A student **cannot** borrow their own item, hold two `PENDING` requests for the same item, or request/be approved for any item (even free) while owing an unpaid due.
- Borrow duration must be `1` to `item.getMaxBorrowDays()`. Total rent = `requestedDays × dailyRentSnapshot`.
- **Easy meeting & phone privacy:** Each request requires a `pickupSpot` and accepts an optional `message`, both shown to the owner in **Requests → Incoming**. Phone numbers are shared **only** to the borrower and owner while status is `BORROWED` or `RETURN_PENDING` (hidden in Browse, Details, `PENDING`, `RETURNED`, `REJECTED`, `CANCELLED`, and Admin lists).
- **On request:** Deducts and holds nothing, requires non-blank `pickupSpot`, zero unpaid due, and `availableBalance >= totalRent` (`0` for free items).
- **On approve:** Re-checks zero unpaid due and `availableBalance >= totalRent`, holds `totalRent`, sets `borrowDate = today` and `dueDate = today + requestedDays`, marks item `BORROWED`, and rejects competing `PENDING` requests.
- **On return (borrower clicks `Return Item`):**
  - **Never blocked**, even if available balance is `Tk 0`.
  - Fixes `lateDays = max(0, daysBetween(dueDate, returnDate))` and `lateFine = lateDays × item.getLateFeePerDay()` (applies to free items too).
  - Keeps `heldAmount = totalRent` (does not hold the fine).
- **On confirm return (owner anytime, or Admin after 2 days pending):**
  - `settled` flag prevents double confirmation or double payout.
  - Transfers held `rent` (`RENT_PAID`/`RENT_RECEIVED`) and deducts **`platformFee = rent / 10`** (rounded down; `0` if free or `< Tk 10`) from the owner's earnings as `PLATFORM_FEE`. No fee on late fines.
  - Pays `finePaidNow = min(lateFine, borrower.getAvailableBalance())` (`FINE_PAID`/`FINE_RECEIVED`) and stores `unpaidDue = lateFine - finePaidNow` in `BorrowRequest.dueRemaining` (never negative).
  - Sets `status = RETURNED`, `settled = true`, `heldAmount = 0`, and restores item to `AVAILABLE`.
  - No rent refund for early returns.
- **Auto-paying unpaid dues:** Whenever a borrower gains available balance — via **top up**, **rent received**, or **fine received** — unpaid dues are automatically paid to their owners **oldest-first** (sorted by `returnedDate`, `returnRequestedDate`, `requestDate`, then creation order) up to the available balance, recording `FINE_PAID` / `FINE_RECEIVED` transactions (`DUE-REQ-###`).

### 5.4 Late Fine Schedule (Polymorphic on `Item`)

| Subclass | `ItemCategory` | Category Field | Late Fee / Day |
| :--- | :--- | :--- | :---: |
| `Book` | `BOOK` ("Book") | `author` | **Tk 5** |
| `DrawingTool` | `DRAWING_TOOL` ("Drawing Tool") | `toolType` | **Tk 10** |
| `Calculator` | `CALCULATOR` ("Calculator") | `model` | **Tk 20** |
| `LabEquipment` | `LAB_EQUIPMENT` ("Lab Equipment") | `courseCode` | **Tk 50** |

Overdue loans (`BORROWED` with `today > dueDate`, or `RETURN_PENDING` with `returnRequestedDate > dueDate`) are highlighted in soft red (`#FEE2E2` background, `#991B1B` text) across Dashboard, Requests, History, and Admin Requests tables.

### 5.5 Ratings, Search & History
- **Ratings:** Only after `RETURNED`, the borrower and owner can each rate the other **once** (`1–5` stars + optional comment). Average rating appears on **Profile** and beside every listed item in **Browse Items**.
- **Search:** Case-insensitive name match (`Searchable.matchesQuery`), category dropdown filter, and `Available only` toggle via overloaded `ItemService.search(...)`. Unlisted items are excluded from search.
- **History:** Two tabs (`Borrowed by me` and `Lent by me`) displaying request ID, item, category, counterparty, conditional phone, dates, days, rent, fine (plus any remaining due), status, and rating state.

### 5.6 Error Handling & Data Safety
- All input fields validate empty text, non-integers, negative numbers, and out-of-range values with user-friendly dialogs. Stack traces are never shown to users.
- Every successful mutation persists immediately via `FileStorage.save`: writes to `data/borrowbox.dat.tmp`, flushes, and moves over `data/borrowbox.dat` (`ATOMIC_MOVE` with `REPLACE_EXISTING` fallback).
- If `data/borrowbox.dat` is missing on startup, `SampleData.createDefaultStore()` seeds and saves fresh data.
- If `data/borrowbox.dat` is unreadable/corrupted, it is renamed to `data/borrowbox.dat.corrupt-<yyyyMMdd-HHmmss>.bak`, the user receives a warning dialog with the backup path, and BorrowBuddy starts cleanly with fresh sample data.
- Every `Serializable` class and custom exception declares `private static final long serialVersionUID = 1L;`.

---

## 6. Data Schema & Class Model

### 6.1 Entity Relationship Diagram (Logical Serialized Schema)

```mermaid
erDiagram
    DATASTORE ||--o{ USER : "users (ArrayList)"
    DATASTORE ||--o{ ITEM : "items (ArrayList)"
    DATASTORE ||--o{ BORROW_REQUEST : "requests (ArrayList)"
    DATASTORE ||--o{ RATING : "ratings (ArrayList)"
    DATASTORE ||--o{ TRANSACTION : "transactions (ArrayList)"

    USER ||--o{ ITEM : "ownerId"
    USER ||--o{ BORROW_REQUEST : "borrowerId / ownerId"
    ITEM ||--o{ BORROW_REQUEST : "itemId"
    BORROW_REQUEST ||--o{ RATING : "requestId (max 2)"
    USER ||--o{ RATING : "fromStudentId / toStudentId"
    USER ||--o{ TRANSACTION : "userId"
```

### 6.2 Class Hierarchy Diagram

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String userId
        -String name
        -String passwordHash
        +hashPassword(String)$ String
        +getRole()* String
        +isAdmin() boolean
    }
    class Student {
        -String phoneNumber
        -int balance
        -int heldAmount
        -int totalEarned
        -int totalSpent
        -ArrayList~Rating~ ratings
        +getPhoneNumber() String
        +getAvailableBalance() int
        +deposit(int)
        +payFromAvailable(int)
        +holdFunds(int)
        +releaseAndPayHeld(int)
        +receiveEarning(int)
    }
    class Admin {
        +getRole() String
        +isAdmin() boolean
    }
    class Rateable {
        <<interface>>
        +addRating(Rating)
        +getAverageRating() double
        +getRatingCount() int
        +getRatings() ArrayList~Rating~
    }
    class Searchable {
        <<interface>>
        +matchesQuery(String) boolean
    }
    class Item {
        <<abstract>>
        -String itemId
        -String name
        -String description
        -ItemCondition condition
        -int dailyRent
        -int maxBorrowDays
        -String ownerId
        -ItemStatus status
        +getCategory()* ItemCategory
        +getLateFeePerDay()* int
        +getExtraDetails()* String
        +getExtraFieldLabel()* String
        +getExtraFieldValue()* String
        +setExtraFieldValue(String)*
    }
    User <|-- Student
    User <|-- Admin
    Rateable <|.. Student
    Searchable <|.. Item
    Item <|-- Book
    Item <|-- Calculator
    Item <|-- LabEquipment
    Item <|-- DrawingTool
```

### 6.3 Exact Entity Field Schemas

#### `DataStore` (`borrowbox.data.DataStore` — root serialized object)
| Field | Type | Default / Pattern | Notes |
| :--- | :--- | :--- | :--- |
| `users` | `ArrayList<User>` | `[]` | Holds `Admin` and `Student` accounts; getter returns copy |
| `items` | `ArrayList<Item>` | `[]` | Holds `Book`, `Calculator`, `LabEquipment`, `DrawingTool`; getter returns copy |
| `requests` | `ArrayList<BorrowRequest>` | `[]` | Full borrow history; getter returns copy |
| `ratings` | `ArrayList<Rating>` | `[]` | All peer ratings; getter returns copy |
| `transactions` | `ArrayList<Transaction>` | `[]` | Immutable financial ledger; getter returns copy |
| `nextItemNumber` | `int` | `101` | Generates `ITM-101`, `ITM-102`, ... |
| `nextRequestNumber` | `int` | `101` | Generates `REQ-101`, `REQ-102`, ... |
| `nextRatingNumber` | `int` | `101` | Generates `RAT-101`, `RAT-102`, ... |
| `nextTransactionNumber` | `int` | `101` | Generates `TXN-101`, `TXN-102`, ... |
| `nextDepositRefNumber` | `int` | `1001` | Generates `DP-1001`, `DP-1002`, ... |

#### `User` / `Student` / `Admin` (`borrowbox.model`)
| Field | Owner Class | Type | Constraints / Notes |
| :--- | :--- | :--- | :--- |
| `userId` | `User` | `String` (`final`) | Unique (case-insensitive), trimmed, no spaces |
| `name` | `User` | `String` | Non-blank |
| `passwordHash` | `User` | `String` (`final`) | 64-char lowercase SHA-256 hex |
| `phoneNumber` | `Student` | `String` (`final`) | Validated 11 digits (`\d{11}`) |
| `balance` | `Student` | `int` | Starts at `0`; always `>= 0` (includes `heldAmount`) |
| `heldAmount` | `Student` | `int` | Starts at `0`; always `0 <= heldAmount <= balance` |
| `totalEarned` | `Student` | `int` | Sum of `RENT_RECEIVED` + `FINE_RECEIVED` |
| `totalSpent` | `Student` | `int` | Sum of `PLATFORM_FEE` + `RENT_PAID` + `FINE_PAID` |
| `ratings` | `Student` | `ArrayList<Rating>` | Ratings received; duplicate `(requestId, fromStudentId)` blocked |

Constants on `Student`: `INITIAL_BALANCE = 0`, `MIN_DEPOSIT = 1`, `MAX_DEPOSIT = 100000`.

#### `Item` & Subclasses (`borrowbox.model`)
| Field | Owner Class | Type | Constraints / Notes |
| :--- | :--- | :--- | :--- |
| `itemId` | `Item` | `String` (`final`) | Pattern `ITM-###` |
| `name` | `Item` | `String` | Non-blank |
| `description` | `Item` | `String` | Non-blank |
| `condition` | `Item` | `ItemCondition` | `NEW`, `LIKE_NEW`, `GOOD`, `FAIR` |
| `dailyRent` | `Item` | `int` | `>= 0` (`0` means Free) |
| `maxBorrowDays` | `Item` | `int` | `>= 1` |
| `ownerId` | `Item` | `String` (`final`) | References `Student.userId` |
| `status` | `Item` | `ItemStatus` | `AVAILABLE`, `BORROWED`, `UNLISTED` |
| `author` | `Book` | `String` | Non-blank; `LATE_FEE_PER_DAY = 5` |
| `toolType` | `DrawingTool` | `String` | Non-blank; `LATE_FEE_PER_DAY = 10` |
| `model` | `Calculator` | `String` | Non-blank; `LATE_FEE_PER_DAY = 20` |
| `courseCode` | `LabEquipment` | `String` | Non-blank; `LATE_FEE_PER_DAY = 50` |

#### `BorrowRequest` (`borrowbox.model.BorrowRequest`)
| Field | Type | Constraints / Notes |
| :--- | :--- | :--- |
| `requestId` | `String` (`final`) | Pattern `REQ-###` |
| `itemId` | `String` (`final`) | References `Item.itemId` |
| `borrowerId` | `String` (`final`) | References `Student.userId` (`!= ownerId`) |
| `ownerId` | `String` (`final`) | References `Student.userId` |
| `requestedDays` | `int` (`final`) | `1..item.maxBorrowDays` |
| `dailyRentSnapshot` | `int` (`final`) | Locked at request time (`>= 0`) |
| `totalRent` | `int` (`final`) | `requestedDays * dailyRentSnapshot` |
| `requestDate` | `LocalDate` (`final`) | Date request submitted |
| `pickupSpot` | `String` (`final`) | Required non-blank meeting location |
| `message` | `String` (`final`) | Optional note to owner (`""` if blank) |
| `borrowDate` | `LocalDate` | Set on `approve()` |
| `dueDate` | `LocalDate` | `borrowDate.plusDays(requestedDays)` |
| `returnRequestedDate` | `LocalDate` | Set when borrower clicks `Return Item` |
| `returnedDate` | `LocalDate` | Set when owner/admin clicks `Confirm Return` |
| `lateDays` | `int` | Fixed when return is submitted (`>= 0`) |
| `lateFine` | `int` | Fixed `lateDays * item.getLateFeePerDay()` |
| `finePaid` | `int` | Portion of `lateFine` paid so far (`0..lateFine`) |
| `dueRemaining` | `int` | Unpaid fine due (`lateFine - finePaid`) |
| `heldAmount` | `int` | `0` (`PENDING`/closed), `totalRent` (`BORROWED`/`RETURN_PENDING`) |
| `settled` | `boolean` | `true` once `confirmReturn()` completes (prevents double payout) |
| `status` | `RequestStatus` | `PENDING`, `BORROWED`, `RETURN_PENDING`, `RETURNED`, `REJECTED`, `CANCELLED` |

#### `Rating` (`borrowbox.model.Rating`)
| Field | Type | Constraints / Notes |
| :--- | :--- | :--- |
| `ratingId` | `String` (`final`) | Pattern `RAT-###` |
| `requestId` | `String` (`final`) | Must reference a `RETURNED` request |
| `fromStudentId` | `String` (`final`) | Must be borrower or owner (`!= toStudentId`) |
| `toStudentId` | `String` (`final`) | Counterparty student ID |
| `stars` | `int` (`final`) | Validated `1..5` |
| `comment` | `String` (`final`) | Optional (trimmed, `""` if blank) |
| `createdAt` | `LocalDate` (`final`) | Date rating submitted |

#### `Transaction` (`borrowbox.model.Transaction`)
| Field | Type | Constraints / Notes |
| :--- | :--- | :--- |
| `transactionId` | `String` (`final`) | Pattern `TXN-###` |
| `userId` | `String` (`final`) | References `Student.userId` |
| `type` | `TransactionType` (`final`) | `DEPOSIT`, `PLATFORM_FEE`, `RENT_PAID`, `RENT_RECEIVED`, `FINE_PAID`, `FINE_RECEIVED` |
| `amount` | `int` (`final`) | Signed: `+` for credit (`DEPOSIT`, `RENT_RECEIVED`, `FINE_RECEIVED`), `-` for debit (`PLATFORM_FEE`, `RENT_PAID`, `FINE_PAID`) |
| `date` | `LocalDate` (`final`) | Transaction date |
| `description` | `String` (`final`) | Human-readable summary |
| `reference` | `String` (`final`) | `DP-####` (top up), `FEE-REQ-###` (10% fee), `RENT-REQ-###` (rent), `FINE-REQ-###` (fine), `DUE-REQ-###` (auto-paid due) |

### 6.4 Enum Reference

| Enum | Values |
| :--- | :--- |
| `ItemCategory` | `BOOK` ("Book", "Author"), `CALCULATOR` ("Calculator", "Model"), `LAB_EQUIPMENT` ("Lab Equipment", "Course Code"), `DRAWING_TOOL` ("Drawing Tool", "Tool Type") |
| `ItemCondition` | `NEW` ("New"), `LIKE_NEW` ("Like New"), `GOOD` ("Good"), `FAIR` ("Fair") |
| `ItemStatus` | `AVAILABLE`, `BORROWED`, `UNLISTED` |
| `RequestStatus` | `PENDING`, `BORROWED`, `RETURN_PENDING`, `RETURNED`, `REJECTED`, `CANCELLED` |
| `TransactionType` | `DEPOSIT`, `PLATFORM_FEE`, `RENT_PAID`, `RENT_RECEIVED`, `FINE_PAID`, `FINE_RECEIVED` |

---

## 7. User Interface & UX Design

- **Entry Window (`LoginFrame`):** Split dark-navy brand panel + Sign In / Register card switcher (Name, Student ID, 11-digit Phone, Password, Confirm) with Enter submit and auto-focus.
- **Main Window (`MainFrame`):** `1280×740` (min `1080×660`, fits `1366×768`), dark sidebar navigation + `CardLayout`, top header with page title, live `Avail / Bal / Held / Due` pill for students, `Refresh` button, and `Log Out`. Every page implements `Refreshable` and refreshes on open.
- **Student Pages (7):** `Dashboard`, `Browse Items`, `My Items`, `Requests` (`Incoming` with `Pickup Spot`, `Message`, conditional `Phone`; `Outgoing` with `Pickup Spot`, conditional `Phone`), `History` (`Borrowed by me` & `Lent by me` with conditional `Phone` & due breakdown), `Wallet` (6 stat cards incl. `Unpaid Due` + `Top Up` + ledger), `Profile` (own phone, average rating + feedback received).
- **Admin Pages (5):** `Income` (`PLATFORM_FEE` revenue, fee count, `10% of Rent` rate, deposits excluded), `Students` (with `Unpaid Due`; phones hidden), `Items`, `Requests` (with `Confirm Stuck Return` button enabled after 2 days pending), `Transactions`.
- **Modal Dialogs (5):** `ItemDialog` (free listing), `ItemDetailsDialog`, `BorrowRequestDialog` (required `Pickup Spot`, optional `Message`, unpaid-due check), `DemoPayDialog` (simple 1-step `Top Up` dialog: amount `1..100000`, `"Demo only, no real money"`), `RatingDialog`.
- **UX Safeguards (`Theme` & panels):**
  - All `JTable` cells are read-only; overdue rows render with continuous soft-red highlight.
  - Action buttons disable cleanly (muted colors + `DEFAULT_CURSOR`) whenever disallowed for the selected row.
  - Table selection is preserved by entity ID across `refreshData()` calls so follow-up actions (e.g., `Relist Item` after `Unlist Item`, `Rate Borrower` after `Confirm Return`) work immediately without re-clicking the row.
  - `Escape` closes all modal dialogs (`Theme.bindEscapeToClose`); `Enter` triggers each dialog's default action.
  - Closing `ItemDialog` or `BorrowRequestDialog` refreshes parent balances unconditionally so mid-dialog top-ups always appear immediately.

---

## 8. OOP Design & Viva Q&A

| Pillar / Concept | Exact Classes & Methods | How It Works |
| :--- | :--- | :--- |
| **Encapsulation** | `Student` (`phoneNumber`, `balance`, `heldAmount`, `deposit`, `payFromAvailable`, `holdFunds`, `releaseAndPayHeld`, `receiveEarning`, `getRatings`), `Item` (`updateDetails`, `markBorrowed`, `markReturned`, `unlist`, `relist`), `BorrowRequest` (`approve`, `reject`, `cancel`, `markReturnRequested`, `confirmReturn`, `payDue`, `settled`), `DataStore` (defensive copy getters) | All fields are `private`, no raw balance/status setters exist, and list getters return `new ArrayList<>(...)` copies. |
| **Inheritance** | `User → Student, Admin`; `Item → Book, Calculator, LabEquipment, DrawingTool`; `BorrowBoxException → ValidationException, AuthenticationException, InsufficientBalanceException, BusinessRuleException, StorageException` | Common identity, hashing, item attributes, lifecycle logic, and exception handling live in parent classes. |
| **Polymorphism (Override)** | `Item.getLateFeePerDay()`, `getCategory()`, `getExtraDetails()`, `getExtraFieldLabel()`, `getExtraFieldValue()`, `setExtraFieldValue()`; `User.getRole()`, `isAdmin()`; `Refreshable.refreshData()` | `BorrowService`, `ItemDialog`, and UI tables operate on `Item`/`User` references with zero `instanceof` chains on item subclasses. |
| **Polymorphism (Overload)** | `ItemService.search(String)`, `search(ItemCategory)`, `search(String, ItemCategory, boolean)`; `BorrowService.requestBorrow` / `approveRequest` / `markReturned` / `confirmReturn` (with optional `LocalDate`) | Same method name accepts different parameter lists for flexible filtering and deterministic testing. |
| **Abstraction** | Abstract classes `User` & `Item`; interfaces `Rateable` (implemented by `Student`) & `Searchable` (implemented by `Item`); service layer (`AuthService`, `ItemService`, `BorrowService`, `WalletService`, `RatingService`) | Hides SHA-256 hashing, storage serialization, validation, and escrow mechanics behind clean contracts. |
| **`ArrayList`** | `DataStore` (`users`, `items`, `requests`, `ratings`, `transactions`), `Student` (`ratings`), filtered query results in services | Dynamic ordered storage that integrates directly with Java serialization and Swing table models. |

### Common Viva Questions & Short Answers
1. **How does BorrowBuddy prevent held rent from being spent twice?** `Student.holdFunds(rent)` increases `heldAmount` while keeping `balance` unchanged, reducing `getAvailableBalance()`. Borrowing checks `getAvailableBalance()`.
2. **When does money move and how is the 10% fee charged?** Rent is held on `approveRequest`; `markReturned` fixes the late fine without blocking; on `confirmReturn` (owner anytime, or Admin after 2 days pending), held rent transfers, `rent / 10` (rounded down) is deducted from the owner's earnings as `PLATFORM_FEE`, and payable fine transfers once (`settled = true`).
3. **What if a borrower cannot cover a late fine on return?** Return is **never** blocked. On confirmation, `min(lateFine, availableBalance)` is paid now and the remainder is stored as `dueRemaining`. The borrower cannot request or be approved for another item until their next top up auto-pays dues oldest-first.
4. **Why are deposits, rent, and late fines not platform income?** `WalletService.getTotalPlatformIncome()` and `getPlatformFeeCount()` count only `TransactionType.PLATFORM_FEE` (`10%` of settled rent, `0` on free items and fines).
5. **How is phone number privacy enforced?** `BorrowService.getCounterpartyPhone(viewer, req)` returns a phone number strictly when `viewer` is the borrower or owner AND `req.canSharePhone()` (`BORROWED` or `RETURN_PENDING`).
6. **Why return `new ArrayList<>(...)` from getters?** Defensive copying prevents callers from mutating internal `DataStore` or `Student` lists and bypassing validation or disk saves.
7. **How is `data/borrowbox.dat` protected against corruption?** `FileStorage.save` writes to `borrowbox.dat.tmp` first and atomically replaces `borrowbox.dat`. Unreadable files are renamed to `.corrupt-<timestamp>.bak` with a user warning before regenerating sample data.

---

## 9. Setup, Accounts, Data Reset & 5-Minute Demo

### Eclipse Import & Run
1. Open Eclipse → **File → Import → General → Existing Projects into Workspace**.
2. Browse to the `BorrowBuddy` folder (`.project` displays project name `BorrowBox`). Click **Finish**.
3. Run `src/borrowbox/Main.java` → **Run As → Java Application**.
4. To run checks, run `src/borrowbox/test/ServiceCheck.java` → **Run As → Java Application**.

### Terminal Build & Run
```bash
cd BorrowBuddy
javac --release 17 -encoding UTF-8 -d bin $(find src -name "*.java")
java -cp bin borrowbox.test.ServiceCheck
java -cp bin borrowbox.Main
```

### Resetting Data
Close the app, delete `data/borrowbox.dat` (and any `data/*.bak` files), and re-run `borrowbox.Main` to regenerate clean sample data relative to today.

### Seeded Sample Data Snapshot

#### Seeded Accounts
| Role | User ID | Password | Phone | Balance | Held | Available | Earned | Spent | Rating | Notes |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| Admin | `admin` | `admin123` | — | — | — | — | — | — | — | Platform income: **`Tk 12`** (`10%` of `Tk 120` rent) |
| Student | `S101` | `1234` | `01710000101` | `Tk 30` | `Tk 0` | `Tk 30` | `Tk 0` | `Tk 120` | `5.0 ★ (1)` | `Tk 150` topped up − `Tk 120` rent paid (`REQ-101`) |
| Student | `S102` | `1234` | `01710000102` | `Tk 158` | `Tk 75` | `Tk 83` | `Tk 120` | `Tk 12` | `5.0 ★ (1)` | `Tk 50` topped up + `Tk 120` rent − `Tk 12` fee; holds `REQ-102` |
| Student | `S103` | `1234` | `01710000103` | `Tk 0` | `Tk 0` | `Tk 0` | `Tk 0` | `Tk 0` | `No ratings` | Pending free request `REQ-103`; demonstrates Top Up flow |

#### Seeded Items (8 Total across 4 Categories: 5 Paid, 3 Free)
| Item ID | Name | Category | Extra Detail | Condition | Rent/Day | Max Days | Owner | Status |
| :--- | :--- | :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| `ITM-101` | Introduction to Algorithms (CLRS) | Book | Author: Cormen, Leiserson, Rivest, Stein | Good | `Tk 20` | `14d` | `S101` | `AVAILABLE` |
| `ITM-102` | Effective Java (3rd Edition) | Book | Author: Joshua Bloch | Like New | `Free (Tk 0)` | `10d` | `S102` | `AVAILABLE` |
| `ITM-103` | Casio fx-991EX ClassWiz | Calculator | Model: fx-991EX | Like New | `Tk 25` | `7d` | `S101` | `BORROWED` (`REQ-102`) |
| `ITM-104` | Casio fx-991ES Plus | Calculator | Model: fx-991ES Plus | Good | `Tk 15` | `5d` | `S101` | `AVAILABLE` |
| `ITM-105` | Digital Multimeter Kit | Lab Equipment | Course Code: EEE-201 | Good | `Tk 40` | `5d` | `S102` | `AVAILABLE` (`REQ-101` returned) |
| `ITM-106` | Arduino Uno R3 Starter Set | Lab Equipment | Course Code: CSE-312 | New | `Free (Tk 0)` | `7d` | `S101` | `AVAILABLE` (`REQ-103` pending) |
| `ITM-107` | Staedtler Technical Compass Set | Drawing Tool | Tool Type: Compass & Divider Kit | Like New | `Tk 15` | `7d` | `S102` | `AVAILABLE` |
| `ITM-108` | A3 Parallel Bar Drawing Board | Drawing Tool | Tool Type: Drafting Board & T-Square | Good | `Free (Tk 0)` | `4d` | `S102` | `BORROWED` (`REQ-104` stuck 3d) |

#### Seeded Requests (Dates Relative to `LocalDate.now()`)
- **`REQ-101` (`RETURNED`, settled):** `S101` borrowed `ITM-105` from `S102` for `3d` (`Tk 120` rent, `Tk 12` `PLATFORM_FEE`, `0` fine), pickup `"EEE Lab Corridor"`, message `"Need it for circuit lab quiz."`, mutual `5 ★` ratings (`RAT-101`, `RAT-102`). Phones hidden after return.
- **`REQ-102` (`BORROWED`, overdue by 2 days):** `S102` borrowed `ITM-103` from `S101` for `3d` (`Tk 75` held, est. fine `Tk 40` at `Tk 20/day`), pickup `"CS Dept Lobby"`, message `"Will return right after exam."`. Phones **visible** between `S101` and `S102`.
- **`REQ-103` (`PENDING`):** `S103` (at `Tk 0`) requested free item `ITM-106` from `S101` for `4d` (`Tk 0` rent), pickup `"Central Library Gate"`, message `"Working on CSE-312 mini project."`. Phones hidden until approved.
- **`REQ-104` (`RETURN_PENDING`, stuck 3 days, not overdue):** `S103` borrowed free item `ITM-108` from `S102` for `3d` (`Tk 0` rent, `Tk 0` fine), returned on time 3 days ago, pickup `"Arch Studio Hall"`, message `"Need board for drafting assignment."`. Phones **visible**; Admin can click **Confirm Stuck Return**.

### 5-Minute Viva Demo Script
1. **Log in as `S103` (`1234`, `Tk 0`):** Publish a new item for **free** (`My Items → Add Item`), then open **Wallet → Top Up** (`"Demo only, no real money"`), enter `100` (Tk 1–100000), confirm instant `DEPOSIT`.
2. **Log in as `S102` (`1234`):** Show `Balance Tk 158`, `Held Tk 75`, `Available Tk 83`; inspect `REQ-102` (`S101`'s phone visible while active!) and click **Return Item** (never blocked; late fine `Tk 40` is shown without holding it).
3. **Log in as `S101` (`1234`):** Open **Requests → Incoming**, inspect `REQ-103`'s pickup spot & message (phone hidden while `PENDING`), approve `REQ-103` (phone now unlocks!), confirm return of `REQ-102` (shows `Tk 75` rent, `-Tk 7` 10% platform fee, `Tk 68` net rent + `Tk 40` fine paid).
4. **Log in as `admin` (`admin123`):** Show **Income** (`PLATFORM_FEE` only: `Tk 12` seeded + `Tk 7` from `REQ-102` = `Tk 19`; deposits/fines excluded), **Students** (with `Unpaid Due`, no phone exposure), **Items**, **Requests** (select `REQ-104` marked `STUCK 2d+` and click **Confirm Stuck Return**), **Transactions**.
5. **Run `ServiceCheck`:** Show all 16 automated checks printing `PASS`.

---

## 10. Verification Results

Verified with Eclipse's embedded OpenJDK 25 compiler targeting `--release 17` (`-encoding UTF-8`) on the clean `BorrowBuddy/` source tree after deleting `data/borrowbox.dat`:

- **Clean Compilation:** `javac --release 17 -encoding UTF-8 -d bin $(find src -name "*.java")` exited with code `0` (0 errors).
- **`borrowbox.test.ServiceCheck` — 16/16 `PASS`:**
  1. `free posting allows listing at Tk 0 with no fee transaction`
  2. `simple top up accepts 1..100000, records DEPOSIT, and rejects out-of-range`
  3. `request, approve, return and confirm: 10% fee rounded down and pays once`
  4. `platform income counts only PLATFORM_FEE (zero on free items and late fines)`
  5. `non-owner blocked; Admin confirms stuck return only after 2 days with same payment rules`
  6. `held money cannot be used for a second loan`
  7. `return is never blocked on low balance; partial fine paid and rest saved as due`
  8. `unpaid due blocks both new request and approval (even for free items)`
  9. `next top up auto-pays unpaid dues oldest-first and reports amount paid`
  10. `receiving rent or fine money auto-pays unpaid dues oldest-first`
  11. `late fine for each item category (free items included)`
  12. `11-digit phone & pickup spot required; phones visible only on approved unfinished loans`
  13. `borrowing own item is blocked and approving one request rejects others`
  14. `rating twice is blocked`
  15. `data survives save and reload (phones, pickup spot, message, holds, dues, PLATFORM_FEE)`
  16. `SampleData has consistent balances, phones, pickup spots, and 10% PLATFORM_FEE`
