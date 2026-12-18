import { Archivo_800ExtraBold } from "@expo-google-fonts/archivo/800ExtraBold";
import { Archivo_900Black } from "@expo-google-fonts/archivo/900Black";
import { Manrope_400Regular } from "@expo-google-fonts/manrope/400Regular";
import { Manrope_500Medium } from "@expo-google-fonts/manrope/500Medium";
import { Manrope_700Bold } from "@expo-google-fonts/manrope/700Bold";
import { Manrope_800ExtraBold } from "@expo-google-fonts/manrope/800ExtraBold";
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
    Archivo_800ExtraBold, Archivo_900Black, Manrope_400Regular, Manrope_500Medium, Manrope_700Bold, Manrope_800ExtraBold,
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

/** Quem vê o quê: sem sessão → entrar; cadastro incompleto → cadastro; prestador → (abas); contratante → (contratante); admin → aviso. */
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
      <Stack.Protected guard={completo && me?.tipo === "ADMIN"}>
        <Stack.Screen name="so-admin" />
      </Stack.Protected>
      <Stack.Protected guard={completo && me?.tipo === "PRESTADOR"}>
        <Stack.Screen name="(abas)" />
      </Stack.Protected>
      <Stack.Protected guard={completo && me?.tipo === "FORNECEDOR"}>
        <Stack.Screen name="(contratante)" />
      </Stack.Protected>
    </Stack>
  );
}
