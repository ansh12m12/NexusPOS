import { router } from "expo-router";
import { useMemo, useState } from "react";
import { FlatList, KeyboardAvoidingView, Platform, Pressable, ScrollView, View } from "react-native";

import { Avatar, Chip, IconButton, SearchBox, TabTitle, useTabPadding } from "@/components/pos/ui";
import { Text } from "@/components/ui/Text";
import { readable } from "@/lib/layout";
import { inr } from "@/lib/pos";
import { useStore } from "@/lib/store";

export default function Customers() {
  const { customers } = useStore();
  const pad = useTabPadding();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<"all" | "dues" | "overdue">("all");
  const total = customers.reduce((s, c) => s + c.balance, 0);
  const owing = customers.filter((c) => c.balance > 0).length;
  const list = useMemo(
    () =>
      customers
        .filter((c) => (filter === "all" ? true : filter === "dues" ? c.balance > 0 : c.balance > 0 && c.lastPaidDaysAgo >= 25))
        .filter((c) => c.name.toLowerCase().includes(query.trim().toLowerCase()) || c.phone.replace(/\s/g, "").includes(query.replace(/\s/g, "")))
        .sort((a, b) => b.balance - a.balance),
    [customers, filter, query],
  );
  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === "ios" ? "padding" : "height"} className="bg-background">
      <FlatList
        data={list}
        keyExtractor={(c) => c.id}
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{ ...pad, ...readable }}
        ListHeaderComponent={
          <View className="gap-item pb-item">
            <TabTitle title="Khata" right={<IconButton sf="person.badge.plus" md="person_add" label="Add customer" onPress={() => router.push("/customers/edit")} />} />
            <View>
              <Text className="text-[15px] text-muted-foreground">To collect from {owing} customers</Text>
              <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[34px] font-bold leading-[41px] text-warning">{inr(total)}</Text>
            </View>
            <SearchBox value={query} onChangeText={setQuery} placeholder="Search name or number" />
            <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginHorizontal: -16 }} contentContainerStyle={{ paddingHorizontal: 16, gap: 8 }}>
              <Chip label="Everyone" selected={filter === "all"} onPress={() => setFilter("all")} />
              <Chip label="Has dues" selected={filter === "dues"} onPress={() => setFilter("dues")} />
              <Chip label="Overdue" selected={filter === "overdue"} onPress={() => setFilter("overdue")} />
            </ScrollView>
          </View>
        }
        ListEmptyComponent={<Text className="py-group text-center text-muted-foreground">No customer here yet.</Text>}
        ItemSeparatorComponent={() => <View className="h-stack" />}
        renderItem={({ item: c }) => (
          <Pressable
            accessibilityRole="button"
            onPress={() => router.push({ pathname: "/customers/[id]", params: { id: c.id } })}
            className="min-h-[68px] flex-row items-center gap-item rounded-card bg-card px-item py-stack active:bg-secondary"
          >
            <Avatar name={c.name} />
            <View className="flex-1">
              <Text className="text-[17px]">{c.name}</Text>
              <Text className="text-[13px] text-muted-foreground">
                {c.balance > 0 ? `Last paid ${c.lastPaidDaysAgo === 0 ? "today" : `${c.lastPaidDaysAgo} days ago`}` : c.area}
              </Text>
            </View>
            {c.balance > 0 ? (
              <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[17px] font-semibold text-warning">{inr(c.balance)}</Text>
            ) : (
              <Text className="text-[15px] text-success">Settled</Text>
            )}
          </Pressable>
        )}
      />
    </KeyboardAvoidingView>
  );
}
