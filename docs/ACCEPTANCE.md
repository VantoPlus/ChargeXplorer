# ChargeXplorer 0.8.1 Public Preview acceptance checklist

Use synthetic data for automated tests. Run physical checks only while parked.

- Build from a clean checkout. Check the package name, version, certificate, launcher, notification artwork, nine languages and both publisher and product marks. Verify English on first use. Test date pickers, comma and point input, portrait, landscape and larger fonts.
- Change the currency and switch languages. Check that the saved currency and older sessions retain their original labels. Check all three tariffs separately for each vehicle and currency. Override a price, finish, then verify that the next session uses the preset.
- Compare the three current columns and delayed start. Try a past departure and a current above the line limit. Clear a saved limit and confirm the recommendation disappears.
- Record AC and DC. Deny notifications, restart during an open session, resume and finish. Add an earlier entry from paper, crossing midnight. Try the same SOC, a future time, a conflicting interval and a later meter correction. Check the meter suggestion after changing the date and after overriding it.
- With a meter at 1240.5, a price of 0.35 and a payment of 11.90, expect 34 kWh and 1274.5 when no final reading is entered. Verify measured energy has priority, reset meters do not inherit cumulative readings and free charging cannot cause division by zero.
- Check profiles with manual input and authorized local ADB separately. Confirm data sources, units, sign, missing readings and vehicle compatibility against independent readings. Verify that edited timestamps stop live autofill. Check the alternate connection test, TXT export, Android share dialog, CSV and charts.
- Open a copy of an earlier journal. Confirm that battery current, cabin temperature and throughput are absent from the forms, charts and CSV. Reopen after appending a new session. Keep a pre-upgrade copy for rollback. Inspect the source archive, Git history, compiled APK, identity, license and assets before distribution. Confirm public files and release checksums independently after publication.
