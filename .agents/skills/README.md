# Skills

A skill is a short, self-contained procedure an agent can load on demand.
Skills live in `.agents/skills/<name>/SKILL.md` and are discovered by the
`name` and `description` in their frontmatter — the body is only read when the
skill is actually used.

## Format

```markdown
---
name: kebab-case-name
description: One sentence describing when to use this skill.
---

# Title

Short introduction.

## Steps

1. First step with a real file path.
2. Second step.
```

Rules:

- `name` must be kebab-case and match the folder name.
- `description` is the trigger — say *when* to use it, not *what* the project is.
- Keep the body short: a checklist, not an essay.
- Use only real paths that exist in this repo.
- Do not duplicate the global rules — link to `../instructions.md` instead.

## Available skills

| Skill | Use it when |
| :--- | :--- |
| [`new-plugin`](new-plugin/SKILL.md) | Creating a brand-new plugin module |
