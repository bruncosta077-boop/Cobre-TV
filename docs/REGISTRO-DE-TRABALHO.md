## 2026-12-10 — Cobre TV 0.48.0-rc.1: busca de letras mais confiável

- Busca LRCLIB prioriza resultados por título, artista, álbum e duração; uma consulta ampla serve como alternativa.
- Falhas temporárias e HTTP 429 não ficam em cache como “sem letra”; resposta e tempo total têm limites. Letras LRC com vários tempos e segundos inválidos são tratadas corretamente; faixas instrumentais têm estado próprio.
- O CI passou em testes unitários, lint e compilação depois de restaurar o arquivo de telas integral; o build que cortava a interface foi rejeitado antes da publicação.
- O APK da Release usa assinatura de depuração do CI e pode não atualizar por cima da instalação atual da TV. A chave antiga ainda não foi encontrada. Não desinstalar nem instalar por cima; nenhum APK foi instalado no aparelho.

## 2026-12-10 — Cobre TV 0.47.0-rc.1: navegação, rede e diagnóstico HDMI

- Release prévia publicada no GitHub. O changelog registra as mudanças de foco do controle remoto, recuperação após retorno da rede e diagnóstico de saída HDMI.
- O CI de release concluiu. O APK oficial da Release foi assinado com certificado diferente do APK que já estava instalado na TV.
- A instalação oficial por cima foi recusada pelo Android por incompatibilidade de assinatura; nenhuma desinstalação foi feita para proteger dados.
- Para manter a TV funcionando, foi instalado por cima um build local de depuração 0.47.0-rc.1, assinado com o certificado já presente. A versão instalada foi confirmada como versionCode 56 / 0.47.0-rc.1. Esse build local não é o mesmo artefato nem a mesma assinatura do APK oficial publicado.
- A chave antiga de distribuição ainda não foi encontrada. Próxima ação segura: localizar essa chave e republicar um APK assinado com ela, ou planejar uma migração explícita com backup antes de trocar a assinatura. Não remover o app atual sem backup.
- A checagem do aparelho mostrou Wi-Fi de 5 GHz com sinal forte e rota digital HDMI listada pelo Android. Isso confirma conectividade e rota anunciada, não uma validação completa do receiver/ARC em cada formato.
- APK oficial da Release e build instalado não devem ser descritos como o mesmo arquivo.

