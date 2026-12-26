---
title: Java
sources: [gradle/nbm-module.gradle, https://docs.oracle.com/en/java/javase/17/]
updated: 2026-12-26
---

# Java

Order when rules conflict: correct, safe, simple, then elegant.

## Size and shape

- One class, one job. Around 300 lines; a new class never above 400; a method that fits on a screen. A form's generated code does not count.
- A class above that must not grow. Changing one: first move a job out in a commit of its own, without a change of behaviour, then change it. Split by job, never by line count: a helper that only makes a method shorter hides the flow.
- A UI class shows and forwards. Decisions, file and network access live in plain classes without Swing, so they can be tested.
- Composition before inheritance. `final` for classes not made to be extended, package-private by default, `public` only for what another package uses.

## Language

- Java 17: records for values, `switch` expressions, pattern matching for `instanceof`, text blocks, `var` where the right side names the type.
- No raw types, no unchecked cast without a reason next to it. The build prints both as warnings: add none.
- Immutable by default: `final` fields, `List.of`, `List.copyOf` at the border of a class.
- `Optional` as a return value, not as a field or parameter. Never return `null` for a collection.
- `java.nio.file` instead of `java.io.File`; name the charset (`StandardCharsets.UTF_8`).

## Errors and resources

- `try`-with-resources for everything that closes: streams, `Files.list`, `Files.walk`, connections.
- Never swallow an exception. Handle it, or log it with its cause: `LOG.log(Level.WARNING, "what failed", ex)`. No `printStackTrace`, no `System.out`.
- Catch the narrowest type. After `InterruptedException` call `Thread.currentThread().interrupt()`.
- The user gets a message that says what to do; the log gets the exception. Never log passwords, tokens or full URLs with credentials.
- Check input where it enters (user, file, network). Inside, trust your own types.

## Simplicity

- KISS, YAGNI: no interface with one implementation, no option nobody asked for.
- DRY is about knowledge, not text: extract when two places must change together.
- Platform and NetBeans API before a new library. A library is packed into the NBM: check size and licence, and name it in the plugin's README.
- Comments say why, not what.
