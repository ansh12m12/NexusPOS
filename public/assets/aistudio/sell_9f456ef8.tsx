import { router } from "expo-router";
import { useMemo, useState } from "react";
import { FlatList, KeyboardAvoidingView, Platform, Pressable, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { useTabBarClearance } from "@/components/floating-tab-bar";
import { Chip, Icon, IconButton, ProductGlyph, SearchBox, TabTitle } from "@/components/pos/ui";
import { Text } from "@/components/ui/Text";
import { categories } from "@/lib/data";
import { impact, tick } from "@/lib/haptics";
import { readable } from "@/lib/layout";
import { cartTotals, inr } from "@/lib/pos";
import { useStore } from "@/lib/store";
import { space } from "@/lib/theme";

export default function Sell() {
  const { products, cart, addToCart, setQty, billDiscount, held } = useStore();
  const insets = useSafeAreaInsets();
  const clearance = useTabBarClearance();
  const [query, setQuery] = useState("");
  const [cat, setCat] = useState("All");
  const list = useMemo(
    () => products.filter((p) => (cat === "All" || p.category === cat) && (p.name.toLowerCase().includes(query.trim().toLowerCase()) || p.barcode.includes(query.trim()))),
    [products, cat, query],
  );
  const totals = cartTotals(cart, products, billDiscount);
  const bottom = clearance + (Platform.OS === "ios" ? insets.bottom : 0);

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === "ios" ? "padding" : "height"} className="bg-background">
      <FlatList
        data={list}
        keyExtractor={(p) => p.id}
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{ paddingTop: (Platform.OS === "ios" ? 0 : insets.top) + space.inset, paddingHorizontal: space.inset, paddingBottom: space.group + (cart.length ? 0 : bottom), ...readable }}
        ListHeaderComponent={
          <View className="gap-item pb-item">
            <TabTitle
              title="Sell"
              right={held.length ? (
                <Pressable accessibilityRole="button" onPress={() => router.push("/sell/held")} className="min-h-[44px] flex-row items-center gap-inline rounded-full bg-card px-item active:opacity-70">
                  <Icon sf="pause.circle" md="pause_circle" size={18} tone="primary" />
                  <Text className="text-[15px] font-semibold text-primary">{held.length} held</Text>
                </Pressable>
              ) : undefined}
            />
            <View className="flex-row gap-stack">
              <SearchBox value={query} onChangeText={setQuery} placeholder="Search item or barcode" />
              <IconButton sf="barcode.viewfinder" md="barcode_scanner" label="Scan barcode" onPress={() => router.push("/sell/scan")} />
            </View>
            <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginHorizontal: -16 }} contentContainerStyle={{ paddingHorizontal: 16, gap: 8 }}>
              {["All", ...categories].map((x) => <Chip key={x} label={x} selected={x === cat} onPress={() => setCat(x)} />)}
            </ScrollView>
          </View>
        }
        ListEmptyComponent={<Text className="py-group text-center text-muted-foreground">No item matches “{query}”.</Text>}
        ItemSeparatorComponent={() => <View className="h-stack" />}
        renderItem={({ item: p }) => {
          const qty = cart.find((l) => l.productId === p.id)?.qty ?? 0;
          const out = p.stock <= 0;
          return (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={`${p.name}, ${inr(p.price)}${out ? ", out of stock" : ", add to bill"}`}
              disabled={out}
              onPress={() => { tick(); addToCart(p.id); }}
              className="min-h-[68px] flex-row items-center gap-item rounded-card bg-card px-item py-stack active:bg-secondary"
              style={{ opacity: out ? 0.5 : 1 }}
            >
              <ProductGlyph category={p.category} />
              <View className="flex-1">
                <Text className="text-[17px]">{p.name}</Text>
                <Text className="text-[13px] text-muted-foreground">{out ? "Out of stock" : `${p.stock} ${p.unit} left`}</Text>
              </View>
              {qty ? (
                <View className="flex-row items-center rounded-full bg-primary/10">
                  <Pressable accessibilityRole="button" accessibilityLabel={`One less ${p.name}`} onPress={() => { tick(); setQty(p.id, qty - 1); }} className="h-[44px] w-[44px] items-center justify-center active:opacity-60">
                    <Icon sf="minus" md="remove" size={18} tone="primary" />
                  </Pressable>
                  <Text style={{ fontVariant: ["tabular-nums"] }} className="min-w-[24px] text-center text-[17px] font-semibold text-primary">{qty}</Text>
                  <Pressable accessibilityRole="button" accessibilityLabel={`One more ${p.name}`} onPress={() => { tick(); setQty(p.id, qty + 1); }} className="h-[44px] w-[44px] items-center justify-center active:opacity-60">
                    <Icon sf="plus" md="add" size={18} tone="primary" />
                  </Pressable>
                </View>
              ) : (
                <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[17px] font-semibold">{inr(p.price)}</Text>
              )}
            </Pressable>
          );
        }}
      />
      {cart.length ? (
        <View style={{ paddingHorizontal: space.inset, paddingTop: space.stack, paddingBottom: bottom + space.stack, ...readable }}>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={`Open bill, ${totals.items} items, ${inr(totals.total)}`}
            onPress={() => { impact(); router.push("/sell/cart"); }}
            className="min-h-[56px] flex-row items-center gap-item rounded-full bg-primary px-margin active:opacity-85"
          >
            <View className="min-w-[28px] items-center rounded-full bg-primary-foreground/20 px-stack py-[2px]">
              <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[15px] font-bold text-primary-foreground">{totals.items}</Text>
            </View>
            <Text className="flex-1 text-[17px] font-semibold text-primary-foreground">View bill</Text>
            <Text style={{ fontVariant: ["tabular-nums"] }} className="text-[17px] font-bold text-primary-foreground">{inr(totals.total)}</Text>
          </Pressable>
        </View>
      ) : null}
    </KeyboardAvoidingView>
  );
}
