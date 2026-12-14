# FindBack – Campus Lost & Found

Students report lost/found items, the system suggests matches automatically, students claim items,
and the administrator approves or rejects claims.

**Tech:** Java 17+ · Swing · SQLite via JDBC · Maven · VS Code (no server, no XAMPP, no frameworks)

## Files (9)
```
src/main/java/edu/findback/
├── Main.java                          starts the database and the window
├── exception/FindBackException.java   parent + 3 nested exceptions
├── model/    User.java                User + nested Student, Admin
│             Item.java, Claim.java
├── db/       Database.java            connection, tables, ALL SQL
├── service/  LostFoundService.java    log file · accounts · items · matching + thread · claims
└── ui/       Theme.java               colours and tiny helpers
              MainFrame.java           the single window: login, register, dashboard + 3 screens
```
Flow: **ui → service → db**.

## Run
```
mvn compile exec:java
```
or open the folder in VS Code and click **Run** above `main` in `Main.java`.

## Where is my data?
`C:\Users\<you>\FindBackData\` holds `findback.db` and `findback_activity.log`.
To reset everything, close the app and delete that folder.

## Login
| Role | Email | Password |
|---|---|---|
| Administrator | admin@findback.com | admin123 |
| Student | click *Create a student account* | – |

## Demo (5 minutes)
1. Register two students: **Asha** and **Ravi**.
2. Asha → *Report Lost Item*: Black Wallet, Accessories, Black, Library.
3. Ravi → *Report Found Item*: Wallet, Accessories, black, Library 2nd floor → a **Possible matches** window appears (90%).
4. Asha → *Search & Browse* → select Ravi's wallet → *Claim* → write identifying details → *My Claims* shows **PENDING**.
5. Admin → *Claim Approval* → select the claim (details appear below) → *Approve*.
6. Asha → *My Claims* shows **APPROVED**; the item has left the browse list (RETURNED).

## Database
```
users  (id PK, name, email UNIQUE, password_hash, role)
items  (id PK, type LOST|FOUND, name, category, colour, location, item_date, description,
        status OPEN|RETURNED, reported_by FK→users)
claims (id PK, item_id FK→items, claimant_id FK→users, proof,
        status PENDING|APPROVED|REJECTED, created_at)
```

## Matching score (match if ≥ 50 of 100)
Category 30 · Name 40 (same 40 / contains 30 / shared word 20) · Colour 15 · Location 15.

## Rules
* Only FOUND, OPEN items can be claimed; not your own; not twice.
* Approve = one transaction: claim APPROVED, item RETURNED, other pending claims REJECTED.
* Passwords are stored as `salt:SHA-256(salt+password)`.
