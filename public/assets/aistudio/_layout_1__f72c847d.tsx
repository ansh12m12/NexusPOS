import { NativeTabs } from "expo-router/native-tabs";

import { usePlatformTabsOptions } from "@/components/native";
import { accentTint, appTabs } from "@/lib/tabs";
import { useAppColorScheme, useThemeColors } from "@/lib/theme";

export default function TabsLayout() {
  const tabs = usePlatformTabsOptions();
  const colors = useThemeColors();
  const scheme = useAppColorScheme();
  return (
    <NativeTabs {...tabs} tintColor={colors.primary} indicatorColor={accentTint[scheme]} labelVisibilityMode="labeled">
      {appTabs.map((tab) => (
        <NativeTabs.Trigger key={tab.name} name={tab.name}>
          <NativeTabs.Trigger.Icon sf={tab.sf} md={tab.md as never} />
          <NativeTabs.Trigger.Label>{tab.title}</NativeTabs.Trigger.Label>
        </NativeTabs.Trigger>
      ))}
    </NativeTabs>
  );
}
