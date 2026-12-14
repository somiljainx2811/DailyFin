<div align="center">

<img src="assets/banner.svg" alt="DailyFin: split trips fairly, shop smarter" width="100%">

<br><br>

<img src="assets/logo.png" alt="DailyFin logo" width="160">

<br>

<img src="https://img.shields.io/badge/Android-8.0%2B-3ED68C?style=for-the-badge&labelColor=1A1C23" alt="Android 8.0+">
<img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-9B6BFF?style=for-the-badge&labelColor=1A1C23" alt="Kotlin and Jetpack Compose">
<img src="https://img.shields.io/badge/C%2B%2B-17-5468F0?style=for-the-badge&labelColor=1A1C23" alt="C++17">
<img src="https://img.shields.io/badge/Privacy-on--device-3ED68C?style=for-the-badge&labelColor=1A1C23" alt="On-device">
<img src="https://img.shields.io/badge/%C2%A9-All_rights_reserved-F5606B?style=for-the-badge&labelColor=1A1C23" alt="All rights reserved">

<br><br>

<b><a href="#features">Features</a> · <a href="#how-it-works">How it works</a> · <a href="#quick-start">Quick start</a> · <a href="#privacy">Privacy</a> · <a href="#faq">FAQ</a></b>

</div>

**DailyFin** is an offline Android app for sharing trip costs and comparing prices while you shop. No account, no ads, no AI.

<a id="features"></a>
## Features

<table><tr>
<td width="33%" valign="top"><h3>Trips</h3>Several payers, any subset of people, and settle-up suggestions.</td>
<td width="33%" valign="top"><h3>Shopping</h3>Ranks packs by unit price, separately for each category.</td>
<td width="33%" valign="top"><h3>Savings</h3>Trip budgets, a savings goal and activity history.</td>
</tr></table>

| Split | Use it for |
|---|---|
| Equal | Everyone ticked pays the same |
| Exact | Set each amount |
| Percent | Percentages adding to 100 |
| Shares | Weighted, such as 2 : 1 : 1 |

**Example:** a ₹500 item bought by 4 of 5 people is ₹125 each. The fifth owes nothing.

<a id="how-it-works"></a>
## How it works

```mermaid
flowchart LR
    UI[Compose screens] --> JNI --> Core[C++ core: split, settle, rank]
    UI --> Data[(JSON file on device)]
```

Money is stored as whole paise, so splits always add up to the total.

<a id="quick-start"></a>
## Quick start

Download the **DailyFin** artifact from the latest run under **Actions** (GitHub sign-in needed), then install `DailyFin.apk`.

To build it yourself you need JDK 17, Android SDK 36 and Gradle 8.11.1:

```bash
cd android && gradle assembleDebug
```

Test the core:

```bash
cmake -B build && cmake --build build && ctest --test-dir build
```

<a id="privacy"></a>
## Privacy

DailyFin requests no internet permission. See [PRIVACY.md](PRIVACY.md).

<a id="faq"></a>
## FAQ

**Who is "you" in a trip?** The first person added.

**Is the savings figure real money?** It is an estimate: the best pick against the costliest option you compared.

## Copyright

**Copyright © 2026 Somil Jain. All rights reserved.** See [LICENSE](LICENSE).
