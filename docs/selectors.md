# Seletores de parsing

Todos os seletores CSS e regex ficam centralizados em
`app/src/main/java/com/buddyapps/ehreader/data/parser/Selectors.kt`.
Se o site mudar o DOM, a alteração deve ser feita apenas nesse arquivo.
O parser (`EHentaiParser.kt`) é a única camada que os consome.

## Listagem de galerias — `parseGalleryList`

| Constante | Seletor | Onde aparece | Uso |
| --- | --- | --- | --- |
| `LIST_CONTAINER` | `table.itg, div.itg` | Busca/listagem de galerias | Confirma que a resposta contém um contêiner de listagem; contêiner ausente vira erro de parsing, exceto mensagem de resultados vazios reconhecida. |
| `LIST_GRID_CARDS` | `div.itg > div.gl1t` | Grade de miniaturas (`/?f_apply=...` com layout de grade) | Cartões de galeria na grade; tentado primeiro. |
| `LIST_TABLE_ROWS` | `table.itg tr` | Tabela padrão/compacta/estendida | Linhas de galeria; `<th>` de cabeçalho é ignorado. |
| `LIST_LINK` | `a[href*='/g/']` | Dentro de cada card/linha | Link para `/g/{gid}/{token}`; `gid`/`token` vêm de `GALLERY_URL_REGEX`. |
| `LIST_TITLE` | `.glink, .gl4t` | Título da galeria | Texto do título; fallback para o texto do link. |
| `LIST_CATEGORY` | `.cn, .cs` | Etiqueta de categoria | Corrida a `EhCategory.fromRaw`. |
| `LIST_THUMB_IMG` | `.glthumb img, .gl2c img, .gl3t img` | Miniatura da capa | URL via `data-src` → `src`; `data:` é descartado. |
| `LIST_UPLOADER` | `.gl4c a, .gl5c a, .gl3e a` | Nome do uploader | Texto do publicador. |
| `LIST_META_CONTAINER` | `.gl5c, .gl3e, .gl5t, .gl4c` | Metadados (nº de páginas) | `PAGES_COUNT_REGEX` extrai "N pages". |
| `LIST_RATING_STAR` | `.ir` | Estrelas de avaliação | `BG_POSITION_REGEX` lê `background-position`. |
| `LIST_TAG_PREVIEW` | `.gt, .gtl` | Tags curtas | `title` ou texto; até 6 entradas. |
| `LIST_POSTED_TIME` | `div[id^='posted_']` | Data de postagem | Texto da data. |
| `LIST_NEXT_LINK` | `a#unext[href]` | Link "next" da paginação | Parâmetro `next` ou `page` → cursor. |
| `LIST_PAGINATION_LINKS` | `table.ptt a[href], .searchnav a[href]` | Paginação numerada | Fallback quando `#unext` não existe. |

## Detalhe da galeria — `parseGalleryDetail` (URL `/g/{gid}/{token}/`)

| Constante | Seletor | Onde aparece | Uso |
| --- | --- | --- | --- |
| `DETAIL_TITLE_MAIN` | `h1#gn` | Título principal | Obrigatório; ausente resulta em erro de parsing (`Unknown`), não em bloqueio. |
| `DETAIL_TITLE_SUB` | `h1#gj` | Título alternativo (japonês) | Subtítulo. |
| `DETAIL_COVER_DIV` | `#gd1 div[style]` | Capa em `background-image` | `CSS_URL_REGEX` extrai a URL. |
| `DETAIL_COVER_IMG` | `#gd1 img` | Capa em `<img>` | Fallback da capa. |
| `DETAIL_CATEGORY` | `#gdc .cs, #gdc .cn` | Categoria | Mapeada para `EhCategory`. |
| `DETAIL_UPLOADER` | `#gdn a` | Uploader | Texto do link. |
| `DETAIL_META_ROWS` | `#gdd table tr` | Tabela de metadados | Cada linha vira par rótulo/valor. |
| `DETAIL_META_LABEL` | `.gdt1` | Rótulo da linha | Ex.: `Posted`, `Language`, `File Size`, `Length`. |
| `DETAIL_META_VALUE` | `.gdt2` | Valor da linha | `Length` → nº de páginas; `Language`; `File Size`. |
| `DETAIL_RATING_LABEL` | `#rating_label` | Nota média | `FLOAT_REGEX`. |
| `DETAIL_RATING_COUNT` | `#rating_count` | Nº de avaliações | `NUMBER_REGEX`. |
| `DETAIL_FAVORITE_COUNT` | `#favcount` | Nº de favoritos | Fallback: metadado `favorited`. |
| `DETAIL_TAG_ROWS` | `#taglist table tr` | Linhas de tags | Namespace por linha. |
| `DETAIL_TAG_NAMESPACE` | `.tc` | Namespace da tag | Remove `:` final (ex.: `artist:`). |
| `DETAIL_TAG_LINKS` | `td > div[id^='td_'] a, td:nth-child(2) a` | Links de cada tag | Nome da tag; `fullTag = namespace:name`. |
| `DETAIL_PAGE_COUNT_SUMMARY` | `p.gpc` | Resumo "of N images" | `TOTAL_IMAGES_REGEX` no parsing de páginas. |

## Miniaturas das páginas — `parseGalleryPageEntries`

| Constante | Seletor | Onde aparece | Uso |
| --- | --- | --- | --- |
| `GALLERY_PAGE_LINKS` | `#gdt a[href*='/s/']` | Galeria de miniaturas | `PAGE_URL_REGEX` extrai `imageToken` e `pageNumber`. |
| `GALLERY_PAGE_IMG` | `img` | Dentro do link da miniatura | URL da miniatura. |
| `GALLERY_PAGE_STYLE_DIV` | `div[style]` | Miniatura em `background-image` | Fallback via `CSS_URL_REGEX`. |

## Página individual do leitor — `parseReaderPageImage` (URL `/s/{token}/{gid}-{page}`)

| Constante | Seletor | Onde aparece | Uso |
| --- | --- | --- | --- |
| `READER_MAIN_IMAGE` | `img#img` | Imagem padrão | `src` absoluto → `resolvedImageUrl`. |
| `READER_ORIGINAL_LINK` | `#i6 a[href*='fullimg'], #i7 a[href*='fullimg']` | Link da imagem original | `originalImageUrl` quando a Qualidade = Original. |
| `READER_LOADFAIL_LINK` | `#loadfail[onclick]` | Link "reload" | `RELOAD_KEY_REGEX` extrai a chave `nl=`. |

## Expressões regulares auxiliares

| Constante | Regex | Uso |
| --- | --- | --- |
| `GALLERY_URL_REGEX` | `/g/(\d+)/([0-9a-fA-F]+)` | `gid` e `token` da URL da galeria. |
| `PAGE_URL_REGEX` | `/s/([0-9a-fA-F]+)/(\d+)-(\d+)` | Token da imagem e nº da página. |
| `CSS_URL_REGEX` | `url\(['"]?([^'")]+)['"]?\)` | URLs em `background-image`. |
| `BG_POSITION_REGEX` | `(-?\d+)px\s+(-?\d+)px` | Cálculo da nota a partir do sprite de estrelas. |
| `NUMBER_REGEX` | `([\d,]+)` | Contagens inteiras; remove separadores de milhar antes de converter. |
| `FLOAT_REGEX` | `(\d+(?:\.\d+)?)` | Nota decimal. |
| `PAGES_COUNT_REGEX` | `([\d,]+)\s+pages?` | Nº de páginas na listagem. |
| `TOTAL_IMAGES_REGEX` | `of\s+([\d,]+)\s+images?` | Total de imagens no resumo da galeria. |
| `RELOAD_KEY_REGEX` | `nl\(['"]([^'"]+)['"]\)` | Chave de recarga do leitor. |

## Páginas de erro

`RequestCoordinator` verifica os códigos HTTP e redirecionamentos antes do parsing; ele trata 401, 403, 404/410, 429, 5xx e resposta excessiva. `checkForErrorPage` examina somente parágrafos/divs curtos de páginas sem marcadores de galeria, buscando as mensagens completas conhecidas de banimento/limite ou login. Texto semelhante em título, tags ou comentários de uma galeria não é erro. Uma lista sem contêiner e sem mensagem conhecida de resultados vazios retorna `Unknown`; uma lista com contêiner e sem cards/linhas é um resultado vazio legítimo.
