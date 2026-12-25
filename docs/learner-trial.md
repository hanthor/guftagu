# Trying the iPhone app with real learners

The plan for story A4.2 of [the iPhone epic](iphone-epic.md): at least three people use the app for two weeks, and their problems are fixed or written up.

**Status:** not started. It needs an iPhone build that people can install (A2.1 to A4.1). The owner invites people and runs the two weeks.

## Before it starts

- [ ] The build is on TestFlight or the App Store, and won't expire during the two weeks.
- [ ] It has everything this plan asks people to use: the tap at the end, "Something's wrong with this one", **Share how it's going** and **Send to the makers**. The button names here are Android's. Correct them if the iPhone's differ.
- [ ] There is an email address for people without a GitHub account. [The feedback plan](feedback-plan.md) wants one before a store release anyway. **None is set up yet.**
- [ ] The [privacy policy](privacy.md) covers the iPhone app and that address.
- [ ] The owner has used the build for a day on a real iPhone.

## Who

Invite five or more, since some will stop early. Someone counts if they:

- have an iPhone on the oldest iOS we support or newer (the epic suggests 18.4);
- know some Urdu or Hindi already, but lose the thread when people speak quickly;
- are 18 or over, and didn't help make the app;
- can practise most days for two weeks.

Try to include one person who reads Nastaliq, one who uses Urdu only, and one who moves over from Android with a backup. Native speakers are welcome for checking the Urdu, but don't count towards the three.

## What each person does

1. **On the first day,** install the app, restore an Android backup if you have one, and note "Practised in the last 30 days" under Progress.
2. **Most days for 14 days,** do what Today offers. About 15 minutes is plenty. Try reminders for at least a few days, and mark a card from a notification.
3. **At the end of a recording,** tap "Too easy", "Just right" or "Too hard", then Finish. The tap is optional.
4. **If a recording is faulty,** tap "Something's wrong with this one" and choose "It sounds read out", "Too slow or too clear", "The sound is bad", "The words don't match", "It's cut off" or "It isn't suitable". That hides it on your phone. Bringing it back removes the fault from your report. A recording that is only hard isn't faulty.
5. **If anything else goes wrong,** report it that day: what you did, what happened, your iPhone and iOS version, and a screenshot if it helps.
6. **After one week and again at the end,** open Progress, **Share how it's going**. Read the text, then choose one:
   - **Send to the makers** opens a GitHub issue with it filled in. You need an account, and **the issue is public under your GitHub name**. It holds up to 120 recordings, faults first.
   - **Share** sends all of it by email or however you like.
7. **At the end,** send "Practised in the last 30 days" again, and answer three questions: What annoyed you most? What did you stop using, and why? Would you keep using it?

The report covers recordings only: ids, ratings, first-try answers and faults. It has no dates and says nothing about crashes, reminders or screens, which is why steps 5 and 7 matter.

## Collecting the problems

Everything ends up as [GitHub issues](https://github.com/hanthor/guftagu/issues). The owner opens one for each separate problem that arrives by email, without the person's name, address or anything private.

To join the recording reports, save the text of each emailed one in its own `.txt` file, starting at the line `guftagu-recordings 1` and with nothing after the last recording. Keep only the newest from each person, and leave out anyone who also sent theirs on GitHub, or they count twice. Don't commit these files. Then:

    gh api --paginate "repos/hanthor/guftagu/issues?state=all" > issues.json
    python3 tools/library/reports.py issues.json person1.txt person2.txt

With GitHub issues the script keeps each person's newest report by itself. It reads every report ever sent, including from Android.

Use its **Reported as faulty** list: `read`, `slow`, `sound`, `words`, `cut` or `unsuitable`, and how many people said so. **Hardest first** will probably be empty, because it needs ten ratings of a recording. Don't lower `--least` to fill it: three people can find faults, but can't rank recordings.

Read what people typed under "Anything to add?" in the issues too. The script ignores it.

## Fixed or written up

Every problem ends in one of these:

- **Fixed:** its issue is closed with a link to the change, the fix is in a build, and the person who reported it has tried it if they can. A faulty recording is fixed when it's corrected or dropped from its pack with `harvest.py --skip`.
- **Written up:** its issue is open and says what happens, how to see it, who it affects and why it's waiting. One issue can list several faulty recordings by id.
- **Not a problem:** its issue is closed with the reason.

Fix lost progress, crashes and anything that stops practice during the trial. The rest can wait until the end.

## Finishing

Keep this list in issue [#19](https://github.com/hanthor/guftagu/issues/19), calling people A, B, C.

| Person | First day | Last day | Days practised | Final report in | Questions answered |
|---|---|---|---|---|---|
| A | | | | | |
| B | | | | | |
| C | | | | | |

"Days practised" is the last "Practised in the last 30 days" less the first. For someone who brought a backup, that can be too low, so ask them.

- [ ] At least three people who count have 14 days between their first and last day, and practised on at least 8 of them.
- [ ] Each of them has sent a final report and answered the questions.
- [ ] `reports.py` has been run on all their reports, and every fault it lists is fixed or written up.
- [ ] Every other problem they raised is fixed, written up, or closed with a reason.
- [ ] A summary in #19 says how many started and finished, what was fixed, and links to what is still open.

When all five are ticked, A4.2 is done. If fewer than three finish, invite more people. Two people for longer doesn't count.
