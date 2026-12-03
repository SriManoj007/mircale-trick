# My Cashbook

A personal tracker for every transaction and your monthly cash flow.

- Record money in, money out and transfers between accounts
- Monthly overview: income, spending, net cash flow, closing balance
- Six-month cash flow chart and spending by category, with optional budgets
- Amounts and dates in Indian format (₹, lakh grouping, day first)
- Import from Gmail bank alerts, pasted SMS, or a bank statement (Excel, CSV, PDF), with a review step
- Cash flow plan: month-end forecast, recurring payments found automatically (with phone reminders), and the financial year (April to March)
- Low-balance alerts per account; bank SMS that show the available balance keep account balances accurate
- Graphical interface: icon tab bar on phones, category icons, spending donut, balance chart with the expected path to month end
- Bill and invoice photos: take or choose a photo; Claude reads the total, date and shop into the entry, and the photo stays attached on the device
- Wealth: net worth from accounts and investments (FDs, bonds, Indian and US stocks, mutual funds, NPS, gold), with gains, maturities, and holdings read from investment app screenshots or a holdings file
- Ask Claude: a built-in chat that answers questions about your money, adds or fixes entries, and explains the app
- Search and filter all entries; export CSV, back up and restore

It is a single file, `index.html`, with no build step. Open it in a browser and
entries are kept in that browser's storage. When published as a Claude artifact
it also keeps a private copy in your account so the book follows you across devices.

## Android app

`MyCashbook.apk` is the same cashbook as a phone app. With SMS permission it reads
bank and card messages from the inbox each time it opens and adds every debit or
credit as a transaction. Everything stays on the phone unless you turn on
Google Drive backup (Setup), which updates one backup file in your Drive every
hour when something has changed. Drive keeps the file's earlier versions.

Source is in `android/` (a WebView around `index.html` plus a small SMS bridge).
Build with `gradle assembleRelease` inside `android/`, with the Android SDK installed.
