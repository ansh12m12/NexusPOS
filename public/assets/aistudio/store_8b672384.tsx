import AsyncStorage from "@react-native-async-storage/async-storage";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";

import {
  seedCustomers, seedLedger, seedMoves, seedProducts, seedSales, seedStaff, seedSuppliers,
  type LedgerEntry, type PayMethod, type Sale, type Staff, type StockMove, type Supplier,
} from "./data";
import { cartTotals, type CartLine, type Customer, type Product } from "./pos";

export type Account = { mode: "online" | "offline"; shop: string; owner: string; contact: string; gstin?: string; address?: string };
export type HeldBill = { id: string; lines: CartLine[]; customerId?: string; heldAt: string };

type Store = {
  ready: boolean;
  account: Account | null;
  signIn: (a: Account) => void;
  signOut: () => void;
  online: boolean;
  setOnline: (v: boolean) => void;
  pending: number;
  syncNow: () => void;
  products: Product[];
  customers: Customer[];
  ledger: LedgerEntry[];
  sales: Sale[];
  moves: StockMove[];
  suppliers: Supplier[];
  staff: Staff[];
  cart: CartLine[];
  billDiscount: number;
  cartCustomerId?: string;
  held: HeldBill[];
  addToCart: (productId: string) => void;
  setQty: (productId: string, qty: number) => void;
  setLineDiscount: (productId: string, discount: number) => void;
  setBillDiscount: (v: number) => void;
  setCartCustomer: (id?: string) => void;
  clearCart: () => void;
  holdBill: () => void;
  resumeBill: (id: string) => void;
  completeSale: (payments: { method: PayMethod; amount: number }[]) => Sale;
  refundSale: (id: string) => void;
  receivePayment: (customerId: string, amount: number, method: string) => void;
  saveProduct: (p: Product) => void;
  moveStock: (productId: string, change: number, note: string) => void;
  saveCustomer: (c: Customer) => void;
  toggleStaff: (id: string) => void;
};

const Ctx = createContext<Store | null>(null);
const KEY = "nexuspos.account";
let seq = 1;
const uid = (p: string) => `${p}${Date.now().toString(36)}${seq++}`;

export function StoreProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false);
  const [account, setAccount] = useState<Account | null>(null);
  const [online, setOnline] = useState(true);
  const [pending, setPending] = useState(0);
  const [products, setProducts] = useState(seedProducts);
  const [customers, setCustomers] = useState(seedCustomers);
  const [ledger, setLedger] = useState(seedLedger);
  const [sales, setSales] = useState(seedSales);
  const [moves, setMoves] = useState(seedMoves);
  const [staff, setStaff] = useState(seedStaff);
  const [cart, setCart] = useState<CartLine[]>([]);
  const [billDiscount, setBillDiscount] = useState(0);
  const [cartCustomerId, setCartCustomer] = useState<string | undefined>();
  const [held, setHeld] = useState<HeldBill[]>([
    { id: "h1", lines: [{ productId: "1", qty: 1, discount: 0 }, { productId: "12", qty: 1, discount: 0 }], customerId: "c6", heldAt: "12:58 pm" },
  ]);

  useEffect(() => {
    AsyncStorage.getItem(KEY)
      .then((raw) => {
        if (raw) {
          const a = JSON.parse(raw) as Account;
          setAccount(a);
          setOnline(a.mode === "online");
          if (a.mode === "offline") setPending(3);
        }
      })
      .catch(() => {})
      .finally(() => setReady(true));
  }, []);

  const touch = useCallback(() => setPending((n) => n + 1), []);

  const value = useMemo<Store>(() => {
    const changed = () => {
      if (!online) touch();
    };
    return {
      ready, account, online, pending, products, customers, ledger, sales, moves, suppliers: seedSuppliers, staff,
      cart, billDiscount, cartCustomerId, held,
      signIn: (a) => {
        setAccount(a);
        setOnline(a.mode === "online");
        setPending(a.mode === "offline" ? 3 : 0);
        AsyncStorage.setItem(KEY, JSON.stringify(a)).catch(() => {});
      },
      signOut: () => {
        setAccount(null);
        AsyncStorage.removeItem(KEY).catch(() => {});
      },
      setOnline,
      syncNow: () => setPending(0),
      addToCart: (productId) =>
        setCart((c) => {
          const found = c.find((l) => l.productId === productId);
          return found
            ? c.map((l) => (l.productId === productId ? { ...l, qty: l.qty + 1 } : l))
            : [...c, { productId, qty: 1, discount: 0 }];
        }),
      setQty: (productId, qty) =>
        setCart((c) => (qty <= 0 ? c.filter((l) => l.productId !== productId) : c.map((l) => (l.productId === productId ? { ...l, qty } : l)))),
      setLineDiscount: (productId, discount) =>
        setCart((c) => c.map((l) => (l.productId === productId ? { ...l, discount } : l))),
      setBillDiscount,
      setCartCustomer,
      clearCart: () => {
        setCart([]);
        setBillDiscount(0);
        setCartCustomer(undefined);
      },
      holdBill: () => {
        if (!cart.length) return;
        const now = new Date();
        const heldAt = now.toLocaleTimeString("en-IN", { hour: "numeric", minute: "2-digit" });
        setHeld((h) => [{ id: uid("h"), lines: cart, customerId: cartCustomerId, heldAt }, ...h]);
        setCart([]);
        setBillDiscount(0);
        setCartCustomer(undefined);
      },
      resumeBill: (id) => {
        const bill = held.find((h) => h.id === id);
        if (!bill) return;
        setHeld((h) => h.filter((x) => x.id !== id));
        setCart(bill.lines);
        setCartCustomer(bill.customerId);
        setBillDiscount(0);
      },
      completeSale: (payments) => {
        const t = cartTotals(cart, products, billDiscount);
        const billNo = Math.max(...sales.map((s) => s.billNo)) + 1;
        const sale: Sale = {
          id: uid("b"), billNo, daysAgo: 0,
          time: new Date().toLocaleTimeString("en-IN", { hour: "numeric", minute: "2-digit" }),
          customerId: cartCustomerId,
          lines: cart.map((l) => {
            const p = products.find((x) => x.id === l.productId)!;
            return { productId: p.id, name: p.name, qty: l.qty, price: p.price, discount: l.discount };
          }),
          discount: t.discount, gst: t.gst, total: t.total, payments,
        };
        setSales((s) => [sale, ...s]);
        setProducts((ps) => ps.map((p) => {
          const l = cart.find((x) => x.productId === p.id);
          return l ? { ...p, stock: Math.max(0, p.stock - l.qty) } : p;
        }));
        const credit = payments.filter((p) => p.method === "Credit").reduce((s, p) => s + p.amount, 0);
        if (credit > 0 && cartCustomerId) {
          setCustomers((cs) => cs.map((c) => (c.id === cartCustomerId ? { ...c, balance: c.balance + credit } : c)));
          setLedger((l) => [{ id: uid("l"), customerId: cartCustomerId, daysAgo: 0, kind: "sale", note: `Bill #${billNo}`, amount: credit }, ...l]);
        }
        setCart([]);
        setBillDiscount(0);
        setCartCustomer(undefined);
        changed();
        return sale;
      },
      refundSale: (id) => {
        setSales((s) => s.map((x) => (x.id === id ? { ...x, refunded: true } : x)));
        changed();
      },
      receivePayment: (customerId, amount, method) => {
        setCustomers((cs) => cs.map((c) => (c.id === customerId ? { ...c, balance: Math.max(0, c.balance - amount), lastPaidDaysAgo: 0 } : c)));
        setLedger((l) => [{ id: uid("l"), customerId, daysAgo: 0, kind: "payment", note: `${method} received`, amount }, ...l]);
        changed();
      },
      saveProduct: (p) => {
        setProducts((ps) => (ps.some((x) => x.id === p.id) ? ps.map((x) => (x.id === p.id ? p : x)) : [p, ...ps]));
        changed();
      },
      moveStock: (productId, change, note) => {
        setProducts((ps) => ps.map((p) => (p.id === productId ? { ...p, stock: Math.max(0, p.stock + change) } : p)));
        setMoves((m) => [{ id: uid("m"), productId, daysAgo: 0, note, change }, ...m]);
        changed();
      },
      saveCustomer: (c) => {
        setCustomers((cs) => (cs.some((x) => x.id === c.id) ? cs.map((x) => (x.id === c.id ? c : x)) : [c, ...cs]));
        changed();
      },
      toggleStaff: (id) => setStaff((s) => s.map((x) => (x.id === id ? { ...x, active: !x.active } : x))),
    };
  }, [ready, account, online, pending, products, customers, ledger, sales, moves, staff, cart, billDiscount, cartCustomerId, held, touch]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useStore(): Store {
  const s = useContext(Ctx);
  if (!s) throw new Error("StoreProvider is missing");
  return s;
}

export const newId = uid;
