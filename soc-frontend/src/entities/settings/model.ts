export type RuntimeSettingItem = {
  group: string;
  name: string;
  value: string;
  source: string;
  editable: boolean;
  note: string | null;
};

export type RuntimeSettings = {
  items: RuntimeSettingItem[];
};
