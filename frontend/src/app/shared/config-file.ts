export const CONFIG_FILE_NAMES = ['devsecops_config.yaml', 'config.yaml'] as const;

export const CONFIG_FILE = CONFIG_FILE_NAMES[0];

export function configFileOf(files: readonly File[]): { file: File; skipped: File[] } | undefined {
  const file =
    files.length === 1
      ? files[0]
      : CONFIG_FILE_NAMES.map((name) => files.find((f) => f.name === name)).find(Boolean);
  return file && { file, skipped: files.filter((f) => f !== file) };
}
