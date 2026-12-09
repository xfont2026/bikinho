import { Tabs } from "expo-router";
import { IconeAba } from "@/componentes/icones";
import { useAvisosPush } from "@/notificacoes";
import { useMeusBicos } from "@/prestador";
import { cor, fonte } from "@/tema";

/** Abas do contratante: acompanhar os bicos, publicar um novo, conta. */
export default function AbasContratante() {
  useAvisosPush();
  // Selo: bicos em que é a vez do contratante (pagar ou confirmar)
  const meus = useMeusBicos();
  const suaVez = (meus.data?.itens ?? []).filter((b) => (b.acoes ?? []).some((a) => a === "pagar" || a === "confirmar")).length;

  return (
    <Tabs screenOptions={{
      headerShown: false,
      tabBarActiveTintColor: cor.destaqueEscuro,
      tabBarInactiveTintColor: cor.suave,
      tabBarStyle: { backgroundColor: cor.superficie, borderTopColor: cor.linha },
      tabBarLabelStyle: { fontFamily: fonte.medio, fontSize: 12 },
      tabBarBadgeStyle: { backgroundColor: cor.destaque, color: cor.tinta, fontFamily: fonte.forte, fontSize: 11 },
      sceneStyle: { backgroundColor: cor.papel },
    }}>
      <Tabs.Screen name="bicos" options={{
        title: "Meus bicos", tabBarBadge: suaVez || undefined,
        tabBarIcon: ({ color }) => <IconeAba nome="trabalhos" color={color} />,
      }} />
      <Tabs.Screen name="publicar" options={{ title: "Publicar", tabBarIcon: ({ color }) => <IconeAba nome="publicar" color={color} /> }} />
      <Tabs.Screen name="conta" options={{ title: "Conta", tabBarIcon: ({ color }) => <IconeAba nome="perfil" color={color} /> }} />
    </Tabs>
  );
}
