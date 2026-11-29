# i-Pilot Voz (v6.0)

App Android que ouve comandos de voz (pt-BR) e "toca" nos botões do app i-Pilot (Minn Kota)
usando um Serviço de Acessibilidade. Não usa Bluetooth/API do motor: ele só aperta os botões na tela.

## Como gerar o APK
**Opção A – Android Studio:** File > Open (esta pasta) > aguarde o Gradle > Build > Build APK(s).
**Opção B – GitHub (sem instalar nada):** crie um repositório, envie estes arquivos, abra a aba Actions >
"Build APK" > Run workflow; baixe o artefato `ipilot-voz-apk` (app-debug.apk).

## Primeiro uso
1. Instale o APK (permita "fontes desconhecidas").
2. Abra o app > permitir microfone e notificações.
3. Ative "i-Pilot Voz" em Acessibilidade (Android pode exigir Configurações > Apps > i-Pilot Voz > ⋮ > "Permitir configurações restritas").
4. Teste a calibração dos botões; confira os "graus por toque" no seu motor.
5. Toque em INICIAR, abra o i-Pilot e fale: "piloto, direita 10".

## Comandos
- aumentar / diminuir velocidade (opcional: "aumentar velocidade 2")
- âncora
- direita / esquerda + graus (5, 10, 15, 20, 25 ... ou por extenso)
- ligar hélice / desligar (ou parar) hélice — o app fala "Hélice ligada" / "Hélice desligada"
- travar rumo (botão N)
- Âncora: o app fala "Âncora ativado". Com âncora ativa, qualquer novo comando desativa a âncora ("Âncora desativado") antes de executar.
- Um ponto verde aparece por 5 s (configurável) sobre o i-Pilot, no local de cada toque.
- A tela do app é só de configuração: escuta, estado do motor, permissões, ajustes e calibração.

## v4
- Reconhecimento de voz OFFLINE contínuo (Vosk, modelo pt-BR pequeno): sem bips, sem internet depois do 1º download (~31 MB, baixado dentro do app).
- Vocabulário restrito aos comandos (opcional), pausa o microfone enquanto o app fala.
- Ponto verde com posição medida e corrigida na tela + ajuste fino em px.
- Corrigido: valores de calibração com vírgula (pt-BR) não eram salvos. Setas ◀▶▲▼ movem 0,5% e salvam na hora.

## v5
- Posições padrão atualizadas para o novo layout do app Minn Kota i-Pilot (Speed +/−, Left/Right, hélice, Spot-Lock, AutoPilot).
- "Travar rumo" agora toca em AutoPilot; "âncora" toca em Spot-Lock.
- Calibrações antigas são ignoradas (novas chaves); o app mostra o último pacote detectado para ajudar a configurar o nome do app.

## v6
- O app controlado agora é o app **Minn Kota** (detectado automaticamente entre os apps instalados, ou escolhido em Ajustes > "Escolher app Minn Kota").
- Detecção do app em primeiro plano mais robusta (janela ativa + eventos de troca de janela).
