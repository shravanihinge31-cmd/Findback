# VIVA NOTES – FindBack

## 1. Summary
A desktop Lost & Found system. Students report lost/found items; when a found item is reported, a background thread
scores it against open lost reports and shows possible matches. Owners claim items with identifying details; the admin
approves or rejects, and approval marks the item RETURNED. Data is in SQLite via JDBC; actions are logged to a text file.

## 2. Architecture
`ui (Swing) → service (rules) → db (SQL) → SQLite file`, with `model` and `exception` shared by all layers.

## 3. Files
| File | Purpose |
|---|---|
| `Main` | Creates DB + admin, opens the window on the Swing thread |
| `FindBackException` | Parent with 3 nested children: `InvalidLoginException`, `DuplicateEmailException`, `InvalidClaimException` |
| `User` | Parent class; nested `Student` and `Admin` override `getDashboardTitle()` |
| `Item`, `Claim` | Data classes (private fields, constructor, getters/setters) |
| `Database` | Connection, `CREATE TABLE`, all queries. `update()` / `query()` run any `PreparedStatement`; `approveClaim()` is the transaction |
| `LostFoundService` | 1 activity log · 2 register/login/hashing · 3 report + overloaded `search` · 4 matching (`MatchTask implements Runnable`) · 5 claim rules |
| `Theme` | Colours, fonts, button/table/form helpers |
| `MainFrame` | One window: login page, register dialog, dashboard; inner classes `ReportPanel`, `BrowsePanel`, `ClaimsPanel` |

## 4. Core Java concepts
| Concept | Where |
|---|---|
| OOP | `User`, `Student`, `Admin`, `Item`, `Claim` |
| Encapsulation | private fields + getters/setters in the model classes |
| Inheritance | `Student`/`Admin` extend `User`; the 3 exceptions extend `FindBackException`; `MainFrame extends JFrame` |
| Polymorphism (overriding) | `getDashboardTitle()`; `MainFrame` calls it on a `User` |
| Overloading | `LostFoundService.search(name)` / `search(name, category, location)`; `log(msg)` / `log(email, action)` |
| Exception handling | custom exceptions + try/catch in the UI |
| Packages | `db`, `model`, `service`, `ui`, `exception` |
| Multithreading | `findMatchesInBackground` + `MatchTask`; result returns via `SwingUtilities.invokeLater` |
| Collections | `ArrayList`, `List`, sorting matches with a comparator |
| JDBC | `Database`: `Connection`, `PreparedStatement`, `ResultSet`, transaction |
| File handling | `LostFoundService.log` with `FileWriter` (append) + `PrintWriter` |

Also used: try-with-resources, interfaces (`Refreshable`, `RowMapper`), nested/inner classes, lambdas, generics (`query<T>`).

## 5. Flows
* **Login:** `MainFrame` → `login()` → `Database.findUser` → hash check → `showDashboard` (tabs by role).
* **Report found + match:** `ReportPanel` → `reportItem` → `Database.insertItem` → new Thread (`MatchTask`) → scores → table in a dialog.
* **Claim:** `BrowsePanel` → `submitClaim` (rule checks) → `Database.insertClaim` (PENDING).
* **Approve:** `ClaimsPanel` → `approveClaim` → `Database.approveClaim` (3 updates, one transaction).

## 6. Viva Q&A
**Why SQLite?** No server needed; the database is one file created automatically.

**What is JDBC?** The standard Java API (`java.sql`) for databases; the sqlite-jdbc jar is the driver.

**Why PreparedStatement?** Values go in `?` placeholders, separate from the SQL text, which prevents SQL injection.

**try-with-resources?** Objects declared in `try ( ... )` are closed automatically, even on errors, so connections never leak.

**How are passwords protected?** Random salt + SHA-256; we store `salt:hash` and recompute on login.

**Encapsulation example?** `Item` fields are private; other classes use `getName()` / `setName()`.

**Inheritance example?** `Student extends User` reuses id, name, email, hash and role. The custom exceptions extend `FindBackException`.

**Polymorphism example?** `getDashboardTitle()` is overridden in `Student` and `Admin`; `MainFrame` calls it on a `User` and the right version runs at run time.

**Overloading vs overriding?** Overloading: same name, different parameters, decided at compile time (`search`). Overriding: a child replaces a parent method with the same signature, decided at run time (`getDashboardTitle`).

**Why custom exceptions?** They name real problems and let the UI show exact messages. They are checked exceptions, so callers must handle them.

**Why a separate thread?** Swing has one UI thread; heavy work on it freezes the window. The matching thread does the work, then `invokeLater` returns to the UI thread (only it may change Swing components).

**How is the thread created?** `new Thread(new MatchTask(...)).start()`; `MatchTask implements Runnable`. We call `start()`, not `run()`.

**Why is `log` synchronized?** Two threads can write to the same file; `synchronized` lets one in at a time.

**Matching algorithm?** Category 30 + name up to 40 + colour 15 + location 15; ≥ 50 is a possible match, best first. Plain string comparison, no ML.

**What is a transaction?** Several SQL operations that all succeed or all fail. `Database.approveClaim` turns off auto-commit, runs 3 updates, `commit()`; on error `rollback()`.

**Primary / foreign keys?** Each table has `id` as primary key. `items.reported_by→users`, `claims.item_id→items`, `claims.claimant_id→users`; `PRAGMA foreign_keys=ON` enforces them.

**Why so few files?** To keep it small and easy to explain: one file for all SQL (`Database`), one for all rules (`LostFoundService`), one window class. The layers are still separate.

**How is a duplicate registration prevented?** `register` checks `findUser` and throws `DuplicateEmailException`; the `UNIQUE` email column is a second safety net.

**What stops claiming your own item?** `submitClaim` compares `reportedBy` with the claimant's id and throws `InvalidClaimException`.

**Where is the data stored?** `C:\Users\<you>\FindBackData\findback.db`, a fixed folder.

**Possible improvements?** Photos, notifications, smarter matching, BCrypt for passwords.

## 7. Demo tips
* Practise the README demo so the match window appears smoothly.
* "Show the thread": `LostFoundService` → `MatchTask implements Runnable` and `.start()`.
* "Show the file": open `findback_activity.log` in the data folder.
* "Show the data": open `findback.db` in DB Browser for SQLite.
