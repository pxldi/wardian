# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Kotlin, Jetpack Compose, single-activity app, minSdk 33. Local-first: one versioned JSON snapshot of the game state (kotlinx.serialization, AtomicFile), AlarmManager for reminders and the end of a focus session, a foreground service for the running session. 3D on an embedded Godot 4.7 engine (Compatibility renderer). No network, no account.

## Users

The owner first: one person who wants to keep good habits and stop putting things off. Public second: the app is open source and anyone may install it, but a feature earns its place by helping the owner in daily use.

## Product Purpose

A habit tracker that also fights procrastination, wrapped in a village builder. Habits, task steps and focus minutes become resources; resources build a village, train an army and win a campaign. The village and the war are the reason to come back. Success: the owner opens it daily, keeps more habits, and starts dreaded tasks sooner.

## Positioning

The paid apps in this niche (Monke: every feature behind a subscription, 3.0 on Play; Finch, Focus Friend and Forest: upsells and paid skins are the top complaint) lock the game behind a paywall. Keepwell is free, GPL-3.0, has no account and no tracking, and never takes back what the user built. It borrows from Clash of Clans (base building, deploy-and-watch battles) and Age of Empires (ages, a campaign of places to take) with their build timers but without gems, paid speed-ups or other players. Focus is the only speed-up.

## Operating Context

- Daily check-ins on a phone, often in short bursts: tick a habit, collect the day's yield, build or train, leave.
- Focus sessions with the phone face-down or in hand, where leaving the app is the failure mode.
- The moment of procrastination: the user knows the task and cannot start it.
- Battles are short (15 to 50 seconds) and always started by the user.

## Capabilities and Constraints

v1 pillars:
1. Habits build a village: each habit brings in food or timber; focus minutes, finished steps and timed habits kept in their window pay embers, which every building needs; buildings yield on active days.
2. War the user starts: a campaign map of seven targets over three Hearth levels; deploy-and-watch battles; iron only comes from war; taken places pay tribute.
3. Defence the user starts: raiders attack the hall in three waves; whatever breaks is repaired at once, win or lose.
4. Start-helpers: a 2-minute start, tasks split into steps, one "now" task at a time.

Out of v1: gods and myth powers, app blocking (needs Accessibility), other players.

Name: Keepwell (a keep, kept well). Resources, four as in Clash of Clans: timber builds, food feeds the army and the forge, iron comes from war, embers come from effort. Hearth levels, each with a name: Spark, Kindling, Ember, then one more per content drop.

## Brand Commitments

- GPL-3.0.
- No store release for now. Releases are GitHub Releases, installable through Obtainium; the README carries an Obtainium badge.
- Must not resemble Monke: no monkeys, bananas, islands-with-cartoon-animals look.
- Must not copy a specific game's names, characters, art or maps.

## Evidence on Hand

None. No users, ratings, testimonials or press exist. Do not invent any.

## Product Principles

- The village is never taken away. A defence repairs everything. Troops sent into an attack are spent, as in Clash of Clans; the ones kept back stay in camp. A missed day costs momentum, never the village.
- War and defence happen only when the user starts them.
- Starting beats finishing: the smallest possible start is always one tap away.
- Every game layer serves a habit or a start; decoration that does neither is cut.
- Local and private by default.
