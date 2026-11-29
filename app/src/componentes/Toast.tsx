import { createContext, useCallback, useContext, useRef, useState, type ReactNode } from "react";
import { Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { cor, fonte, raio } from "../tema";

const Ctx = createContext<(msg: string) => void>(() => undefined);

/** Aviso curto no rodapé, some sozinho. Fica acima da barra de abas. */
export function ProvedorToast({ children }: { children: ReactNode }) {
  const ins = useSafeAreaInsets();
  const [msg, setMsg] = useState<string | null>(null);
  const t = useRef<ReturnType<typeof setTimeout>>(undefined);
  const mostrar = useCallback((m: string) => {
    setMsg(m);
    clearTimeout(t.current);
    t.current = setTimeout(() => setMsg(null), 3500);
  }, []);
  return (
    <Ctx.Provider value={mostrar}>
      {children}
      {msg && (
        <View pointerEvents="none" accessibilityLiveRegion="polite"
          style={{ position: "absolute", left: 16, right: 16, bottom: ins.bottom + 76, alignItems: "center" }}>
          <View style={{ backgroundColor: cor.tinta, borderRadius: raio.controle, paddingVertical: 12, paddingHorizontal: 16, maxWidth: 480 }}>
            <Text style={{ color: "#fff", fontFamily: fonte.texto, fontSize: 15 }}>{msg}</Text>
          </View>
        </View>
      )}
    </Ctx.Provider>
  );
}

export const useToast = () => useContext(Ctx);
