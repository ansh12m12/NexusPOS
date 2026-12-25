import { router } from "expo-router";
import { colorScheme } from "nativewind";
import { useState } from "react";
import { View } from "react-native";

import { SegmentedControl } from "@/components/native";
import { Avatar, Icon, Page, Row, Section, TabTitle, Tag } from "@/components/pos/ui";
import { Text } from "@/components/ui/Text";
import { useStore } from "@/lib/store";

type Look = "system" | "light" | "dark";

export default function More() {
  const { account, signOut, held, pending } = useStore();
  const [look, setLook] = useState<Look>("system");
  const i = (sf: string, md: string) => <Icon sf={sf} md={md} tone="primary" />;
  return (
    <Page tab>
      <TabTitle title="More" />
      <Section>
        <View className="flex-row items-center gap-item p-inset">
          <Avatar name={account?.shop ?? "Shop"} size={52} />
          <View className="flex-1">
            <Text className="text-[17px] font-semibold">{account?.shop}</Text>
            <Text className="text-[13px] text-muted-foreground">{account?.owner}, {account?.contact}</Text>
          </View>
          <Tag label={account?.mode === "online" ? "Online" : "Offline"} tone={account?.mode === "online" ? "success" : "warning"} />
        </View>
        {account?.mode === "offline" ? <Row title="Link this shop online" detail="Back up and use on other phones" left={i("icloud.and.arrow.up", "cloud_upload")} href="/auth/link" /> : null}
      </Section>
      <Section title="Business">
        <Row title="Reports" left={i("chart.bar", "bar_chart")} href="/reports" />
        <Row title="Sales history" left={i("doc.text", "receipt_long")} href="/history" />
        <Row title="Held bills" value={held.length ? String(held.length) : undefined} left={i("pause.circle", "pause_circle")} href="/sell/held" />
      </Section>
      <Section title="Shop">
        <Row title="Shop profile" left={i("storefront", "storefront")} href="/settings/shop" />
        <Row title="Staff and roles" left={i("person.2", "group")} href="/settings/staff" />
        <Row title="Receipt" left={i("scroll", "receipt")} href="/settings/receipt" />
        <Row title="Tax" left={i("percent", "percent")} href="/settings/tax" />
        <Row title="Printer" left={i("printer", "print")} href="/settings/printer" />
      </Section>
      <Section title="App">
        <Row title="Backup and sync" value={pending ? `${pending} waiting` : undefined} valueTone="warning" left={i("arrow.triangle.2.circlepath", "sync")} href="/settings/sync" />
        <Row title="Language" value="English" left={i("character.bubble", "translate")} href="/settings/language" />
        <View className="gap-stack p-inset">
          <Text className="text-[17px]">Appearance</Text>
          <SegmentedControl
            options={[{ label: "Automatic", value: "system" }, { label: "Light", value: "light" }, { label: "Dark", value: "dark" }]}
            value={look}
            onChange={(v: Look) => { setLook(v); colorScheme.set(v); }}
          />
        </View>
      </Section>
      <Section>
        <Row title="Sign out" onPress={() => { signOut(); router.replace("/welcome"); }} left={i("rectangle.portrait.and.arrow.right", "logout")} />
        <Row title="Delete account" destructive href="/settings/delete" left={<Icon sf="trash" md="delete" tone="destructive" />} />
      </Section>
      <Text className="text-center text-[13px] text-muted-foreground">NexusPOS, sample data for demonstration</Text>
    </Page>
  );
}
