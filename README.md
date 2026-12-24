# KHBuilder (Android)

Aplicativo Android nativo em **Kotlin + Jetpack Compose + OpenGL ES 2.0** para explorar e montar ambientes 3D utilizando os **123 modelos reais OBJ/MTL com texturas** do catálogo `3DModels` (Blend Swap CC-0 e CC-BY 3.0).

## Recursos principais

- **Catálogo de 123 Modelos 3D**: Busca instantânea, filtros por categoria (Sala de estar, Quarto, Cozinha, Banheiro, Escritório, Iluminação, Exterior, Veículos, Personagens, Diversos) e por licença (`CC-0` / `CC-BY`).
- **Inspetor 3D Interativo (OpenGL ES 2.0)**: Carregamento real de malhas `.obj`, materiais `.mtl` e texturas; gestos de órbita 360°, pinça para zoom, toque duplo para centralizar, auto-rotação, caixa delimitadora de dimensões, 4 presets de iluminação (*Estúdio*, *Quente*, *Dia*, *Planta*) e paleta de materiais extraída do arquivo.
- **Estúdio 3D (Room Builder)**: Visualização do ambiente em 3D com paredes inteligentes em corte (*cutaway*) que se ocultam automaticamente ao girar a câmera, múltiplos estilos de piso e parede, e dock de transformação (girar ±45°, escala, elevação, duplicar e remover móveis).
- **Editor de Planta Baixa 2D (CAD)**: Ferramentas para **Mover**, desenhar **Paredes**, abrir **Portas** (com arco de abertura) e **Janelas**, adicionar **Cotas/Medidas**, inserir **Rótulos** de texto, bússola solar e grade de 25 cm.
- **Múltiplos Andares & Texturas Reais**: Suporte a níveis (*Térreo*, *1º Andar*, visualização empilhada em 3D) e **16 texturas reais** importadas da biblioteca `Textures/eteks-scopia` do Sweet Home 3D (pisos e paredes aplicados em tempo real no OpenGL ES 2.0).
- **Exportação de Planta Baixa**: Compartilhamento da planta em PNG de alta resolução com cotas, aberturas, bússola e carimbo técnico.
- **Projetos e Favoritos**: Criação, duplicação, edição e remoção de ambientes com persistência local automática e miniaturas da planta baixa.

## Atribuição e Licenças

Os modelos 3D e texturas são oriundos das bibliotecas *Sweet Home 3D Blend Swap CC-0*, *CC-BY 3.0* e *eTeks/Scopia Textures*. Consulte os arquivos em `licenses/`.
