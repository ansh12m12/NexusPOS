import { router } from "expo-router";
import { useMemo, useState } from "react";
import { FlatList, KeyboardAvoidingView, Platform, Pressable, ScrollView, View } from "react-native";

import { Chip, Icon, IconButton, ProductGlyph, SearchBox, StockTag, TabTitle, useTabPadding } from "@/components/pos/ui";
import { Text } from "@/components/ui/Text";
import { readable } from "@/lib/layout";
import { inr, stockLevel } from "@/lib/pos";
import { useStore } from "@/lib/store";

const links = [
  { label: "Stock in", sf: "arrow.down.to.line", md: "download", href: "/stock/in" },
  { label: "Adjust", sf: "plusminus", md: "exposure", href: "/stock/adjust" },
  { label: "Suppliers", sf: "truck.box", md: "local_shipping", href: "/stock/suppliers" },
  { label: "Categories", sf: "square.grid.2x2", md: "grid_view", href: "/stock/categories" },
] as const;

export default function Stock() {
  const { products } = useStore();
  const pad = useTabPadding();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<"all" | "low" | "out">("all");
  const lowCount = products.filter((p) => stockLevel(p) === "low").length;
  const outCount = products.filter((p) => stockLevel(p) === "out").length;
  const value = products.reduce((s, p) => s + p.cost * p.stock, 0);
  const list = useMemo(
    () => products.filter((p) => (filter === "all" || stockLevel(p) === filter) && p.name.toLowerCase().includes(query.trim().toLowerCase())),
    [products, filter, query],
  );
  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === "ios" ? "padding" : "height"} className="bg-background">
      <FlatList
        data={list}
        keyExtractor={(p) => p.id}
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{ ...pad, ...readable }}
        ListHeaderComponent={
          <View className="gap-item pb-item">
            <TabTitle title="Stock" right={<IconButton sf="plus" md="add" label="Add product" onPress={() => router.push("/stock/edit")} />} />
            <Text className="text-[15px] text-muted-foreground">{products.length} products worth {inr(Math.round(value))} at cost</Text>
            <View className="flex-row gap-stack">
              {links.map((l) => (
                <Pressable key={l.label} accessibilityRole="button" onPress={() => router.push(l.href)} className="min-h-[64px] flex-1 items-center justify-center gap-inline rounded-control bg-card px-inline py-stack active:bg-secondary">
                  <Icon sf={l.sf} md={l.md} size={20} tone="primary" />
                  <Text className="text-[13px] font-semibold">{l.label}</Text>
                </Pressable>
              ))}
            </View>
            <SearchBox value={query} onChangeText={setQuery} placeholder="Search products" />
            <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginHorizontal: -16 }} contentContainerStyle={{ paddingHorizontal: 16, gap: 8 }}>
              <Chip label="All" selected={filter === "all"} onPress={() => setFilter("all")} />
              <Chip label={`Low (${lowCount})`} selected={filter === "low"} onPress={() => setFilter("low")} />
              <Chip label={`Out (${outCount})`} selected={filter === "out"} onPress={() => setFilter("out")} />
            </ScrollView>
          </View>
        }
        ListEmptyComponent={<Text className="py-group text-center text-muted-foreground">Nothing here. Add a product with the plus button.</Text>}
        ItemSeparatorComponent={() => <View className="h-stack" />}
        renderItem={({ item: p }) => (
          <Pressable
            accessibilityRole="button"
            onPress={() => router.push({ pathname: "/stock/[id]", params: { id: p.id } })}
            className="min-h-[68px] flex-row items-center gap-item rounded-card bg-card px-item py-stack active:bg-secondary"
          >
            <ProductGlyph category={p.category} />
            <View className="flex-1">
              <Text className="text-[17px]">{p.name}</Text>
              <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[13px] text-muted-foreground">{inr(p.price)} per {p.unit}</Text>
            </View>
            <StockTag level={stockLevel(p)} stock={p.stock} unit={p.unit} />
          </Pressable>
        )}
      />
    </KeyboardAvoidingView>
  );
}
