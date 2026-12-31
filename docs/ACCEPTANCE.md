# ChargeXplorer 0.9.0 Public Preview acceptance checklist

Use synthetic data for automated tests. Run physical checks only while parked.

- Build from a clean checkout. Check the package name, version, certificate, launcher, notification artwork, nine languages and both publisher and product marks. Verify English on first use. Test date pickers, comma and point input, portrait, landscape and larger fonts.
- Change the currency and switch languages. Check that the saved currency and older sessions retain their original labels. Check all three tariffs separately for each vehicle and currency. Override a price, finish, then verify that the price and manual selection persist for this charging type.
- Compare the three current columns and delayed start. Try a past departure and a current above the line limit. Clear a saved limit and confirm the recommendation disappears.
- Record AC and DC. Deny notifications, restart during an open session, resume and finish. Add an earlier entry from paper, crossing midnight. Try the same SOC, a future time, a conflicting interval and a later meter correction. Check the meter suggestion after changing the date and after overriding it.
- At home enter meter readings 12500 and 12550, station energy 45 and battery readings 13.5 and 56.7. Expect station loss 10%, vehicle loss 4%, total loss 13.6%. For public charging at 0.35 and payment 11.90 expect 34 kWh estimated at the station with unknown grid energy. Verify measured energy takes priority.
- Check profiles with manual input and authorized local ADB separately. Confirm data sources, units, sign, missing readings and vehicle compatibility against independent readings. Verify that edited timestamps stop live autofill. Check the alternate connection test, TXT export, Android share dialog, CSV and charts.
- Open a copy of an earlier journal. Confirm that battery current, cabin temperature and throughput are absent from the forms, charts and CSV. Reopen after appending a new session. Keep a pre-upgrade copy for rollback. Inspect the source archive, Git history, compiled APK, identity, license and assets before distribution. Confirm public files and release checksums independently after publication.
- Test all four routes, corrections, import with duplicates, overlaps and a malformed row. Verify that only confirmed valid batches change the journal.
- Check updates in System information. Reject mismatched package, signature, digest and older builds. Confirm the Android installer appears only after authorization.
