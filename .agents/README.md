# Agent instructions

This folder holds instructions for AI coding agents working in this repository.
Everything here is written in **English** so that any model or tool can read it
without translation surprises.

## How agents find these files

Different tools look in different places. This repo supports the common ones:

| File / folder | Used by |
| :--- | :--- |
| `AGENTS.md` (repo root) | Codex, Cursor, Zed, and most agents that follow the `AGENTS.md` convention |
| `.agents/instructions.md` | Agents that read the `.agents/` folder directly |
| `.agents/skills/<name>/SKILL.md` | Agents that support the Agent Skills format |
| `AI_PROMPT.md` (repo root) | Manual paste into chat assistants without file access |

`AGENTS.md` at the root is the entry point. It links here.

## Layout

```text
.agents/
├── README.md          ← you are here
├── instructions.md    ← the rules every agent must follow
└── skills/
    ├── README.md      ← how to write a skill
    └── new-plugin/
        └── SKILL.md   ← example skill: scaffold a new plugin
```

## Keeping it in sync

`AI_PROMPT.md` (root) and `.agents/instructions.md` cover the same ground.
If you change an architectural rule, update **both**. The deep reference for
project facts, performance rules, and the definition of done lives in
`AI_PROMPT.md`; `.agents/instructions.md` adds the agent-specific workflow.

## Adding a new skill

1. Create `.agents/skills/<kebab-case-name>/SKILL.md`.
2. Start the file with YAML frontmatter:

   ```yaml
   ---
   name: kebab-case-name
   description: One sentence that says when to use this skill.
   ---
   ```

3. Write the steps as a short, numbered procedure with file paths.
4. Reference real files in this repo — no invented paths.

See `.agents/skills/README.md` for details and `.agents/skills/new-plugin/SKILL.md`
for a working example.
