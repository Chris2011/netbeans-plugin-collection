# LLM wiki

Rules for agents that write code in this collection: Java and Swing practice, tied to how this repository really works. People may read it too, but it is written to be loaded by an agent: short pages, one topic each, rules first.

## How to use it

1. Read only the pages the task needs (see the index).
2. A project convention beats a general rule. A rule of the wiki beats your habit.
3. If code and wiki disagree, check which is right, then fix the wrong one. Older code breaks some of these rules: improve what you touch, leave the rest.

## Index

| Page | Read it when |
| --- | --- |
| [Project conventions](project-conventions.md) | any change: where code belongs, build files, versions |
| [Java](java.md) | writing or changing a class |
| [Swing UI](swing-ui.md) | panels, dialogs, windows, forms, the event thread |
| [NetBeans Platform](netbeans-platform.md) | actions, layer, options, lookup, dependencies of a module |
| [Testing](testing.md) | unit tests, GUI tests, what must be green |
| [Log](log.md) | what changed in this wiki, and when |

## Page format

```markdown
---
title: Short name
sources: [official pages or repository files the page rests on]
updated: YYYY-MM-DD
---
```

Then the rules. Each rule says what to do and why, and names a file in this repository when one shows it. A page stays under about 100 lines; when it grows, split it and add the new page to the index.
