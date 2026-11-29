import { BricolageGrotesque_700Bold } from "@expo-google-fonts/bricolage-grotesque/700Bold";
import { BricolageGrotesque_800ExtraBold } from "@expo-google-fonts/bricolage-grotesque/800ExtraBold";
import { HankenGrotesk_400Regular } from "@expo-google-fonts/hanken-grotesk/400Regular";
import { HankenGrotesk_500Medium } from "@expo-google-fonts/hanken-grotesk/500Medium";
import { HankenGrotesk_600SemiBold } from "@expo-google-fonts/hanken-grotesk/600SemiBold";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useFonts } from "expo-font";
import { Stack } from "expo-router";
import * as SplashScreen from "expo-splash-screen";
import { StatusBar } from "expo-status-bar";
import { useEffect, useState } from "react";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { ProvedorToast } from "@/componentes/Toast";
import { ProvedorSessao, useSessao } from "@/sessao";
import { cor } from "@/tema";

SplashScreen.preventAutoHideAsync();

export default function Raiz() {
  const [fontes, erroFontes] = useFonts({
    BricolageGrotesque_700Bold, BricolageGrotesque_800ExtraBold,
    HankenGrotesk_400Regular, HankenGrotesk_500Medium, HankenGrotesk_600SemiBold,
  });
  const [qc] = useState(() => new QueryClient({ defaultOptions: { queries: { retry: 1, staleTime: 15_000 } } }));
  if (!fontes && !erroFontes) return null;

  return (
    <SafeAreaProvider>
      <QueryClientProvider client={qc}>
        <ProvedorSessao>
          <ProvedorToast>
            <StatusBar style="dark" />
            <Rotas />
          </ProvedorToast>
        </ProvedorSessao>
      </QueryClientProvider>
    </SafeAreaProvider>
  );
}

/** Quem vê o quê: sem sessão → entrar; cadastro incompleto → cadastro; contratante → aviso; prestador → abas. */
function Rotas() {
  const { carregando, me } = useSessao();
  useEffect(() => { if (!carregando) SplashScreen.hideAsync(); }, [carregando]);
  if (carregando) return null;

  const completo = !!me?.cadastroCompleto;
  return (
    <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: cor.papel } }}>
      <Stack.Protected guard={!me}>
        <Stack.Screen name="entrar" />
      </Stack.Protected>
      <Stack.Protected guard={!!me && !completo}>
        <Stack.Screen name="cadastro" />
      </Stack.Protected>
      <Stack.Protected guard={completo && me?.tipo !== "PRESTADOR"}>
        <Stack.Screen name="so-prestador" />
      </Stack.Protected>
      <Stack.Protected guard={completo && me?.tipo === "PRESTADOR"}>
        <Stack.Screen name="(abas)" />
      </Stack.Protected>
    </Stack>
  );
}
