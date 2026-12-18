import { Tabs } from "expo-router";
import { IconeAba } from "@/componentes/icones";
import { useAvisosPush } from "@/notificacoes";
import { useMeusBicos } from "@/prestador";
import { cor, fonte } from "@/tema";

export default function Abas() {
  useAvisosPush();
  // Selo na aba: trabalhos em que é a sua vez (marcar concluído ou responder contestação).
  const meus = useMeusBicos();
  const pendentes = (meus.data?.itens ?? [])
    .filter((b) => (b.acoes ?? []).some((a) => a === "concluir" || a === "responder_contestacao")).length;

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
      <Tabs.Screen name="index" options={{ title: "Bicos perto", tabBarIcon: ({ color }) => <IconeAba nome="perto" color={color} /> }} />
      <Tabs.Screen name="trabalhos" options={{
        title: "Trabalhos", tabBarBadge: pendentes || undefined,
        tabBarIcon: ({ color }) => <IconeAba nome="trabalhos" color={color} />,
      }} />
      <Tabs.Screen name="perfil" options={{ title: "Perfil", tabBarIcon: ({ color }) => <IconeAba nome="perfil" color={color} /> }} />
    </Tabs>
  );
}
