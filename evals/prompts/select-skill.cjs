const { readdirSync, readFileSync } = require('node:fs');
const path = require('node:path');

const skillRoot = path.resolve(__dirname, '../..');

module.exports = ({ vars }) => {
  const installed = readdirSync(skillRoot, { withFileTypes: true })
    .filter((entry) => entry.isDirectory() && /^java-[a-z0-9-]+$/.test(entry.name))
    .map((entry) => entry.name)
    .filter((name) => !vars.available_skill || vars.available_skill === name)
    .sort();
  if (installed.length === 0) {
    throw new Error('No matching skills for the routing case');
  }

  const catalog = installed.map((name) => {
    const text = readFileSync(path.join(skillRoot, name, 'SKILL.md'), 'utf8');
    const match = text.match(/^---\r?\n([\s\S]+?)\r?\n---(?:\r?\n|$)/);
    if (!match) {
      throw new Error(`Missing frontmatter for ${name}`);
    }
    return match[1];
  }).join('\n\n');

  return [
    'Select the single most relevant available skill for the primary task.',
    'Use only the catalog and project instructions below. Do not read files or solve the task.',
    'If none applies, answer none. Return only the exact skill name or none.',
    `Available skills:\n${catalog}`,
    `Project instructions:\n${vars.project_instructions || '(none provided)'}`,
    `Task:\n${vars.task}`,
  ].join('\n\n');
};
