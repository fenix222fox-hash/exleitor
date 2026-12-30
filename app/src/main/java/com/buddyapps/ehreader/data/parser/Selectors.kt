package com.buddyapps.ehreader.data.parser

/**
 * Seletores CSS e expressões regulares centralizados para parsing do E-Hentai e ExHentai.
 * Qualquer alteração no DOM do site deve ser ajustada apenas neste objeto.
 */
object Selectors {
    // Listagem de galerias (tabela padrão/compacta/estendida e grade de miniaturas)
    const val COMMENT_BLOCK = "#cdiv .c1"
    const val COMMENT_META = ".c3"
    const val COMMENT_SCORE = ".c4, [id^=comment_score_]"
    const val COMMENT_BODY = ".c6"
    const val FAVORITE_FOLDER = "div.fp"
    const val LIST_CONTAINER = "table.itg, div.itg"
    const val LIST_TABLE_ROWS = "table.itg tr"
    const val LIST_GRID_CARDS = "div.itg > div.gl1t"
    const val LIST_LINK = "a[href*='/g/']"
    const val LIST_TITLE = ".glink, .gl4t"
    const val LIST_CATEGORY = ".cn, .cs"
    const val LIST_THUMB_IMG = ".glthumb img, .gl1e img, .gl2c img, .gl3t img"
    const val LIST_UPLOADER = ".gl4c a, .gl5c a, .gl3e a"
    const val LIST_META_CONTAINER =
        ".gl5c, .gl3e, .gl5t, .gl4c"
    const val LIST_RATING_STAR = ".ir"
    const val LIST_TAG_PREVIEW = ".gt, .gtl"
    const val LIST_POSTED_TIME = "div[id^='posted_']"
    const val LIST_NEXT_LINK = "a#unext[href]"
    const val LIST_PAGINATION_LINKS = "table.ptt a[href], .searchnav a[href]"

    // Detalhe da galeria (/g/{gid}/{token}/)
    const val DETAIL_TITLE_MAIN = "h1#gn"
    const val DETAIL_TITLE_SUB = "h1#gj"
    const val DETAIL_COVER_DIV = "#gd1 div[style]"
    const val DETAIL_COVER_IMG = "#gd1 img"
    const val DETAIL_CATEGORY = "#gdc .cs, #gdc .cn"
    const val DETAIL_UPLOADER = "#gdn a"
    const val DETAIL_META_ROWS = "#gdd table tr"
    const val DETAIL_META_LABEL = ".gdt1"
    const val DETAIL_META_VALUE = ".gdt2"
    const val DETAIL_RATING_LABEL = "#rating_label"
    const val DETAIL_RATING_COUNT = "#rating_count"
    const val DETAIL_FAVORITE_COUNT = "#favcount"
    const val DETAIL_TAG_ROWS = "#taglist table tr"
    const val DETAIL_TAG_NAMESPACE = ".tc"
    const val DETAIL_TAG_LINKS = "td > div[id^='td_'] a, td:nth-child(2) a"
    const val DETAIL_PAGE_COUNT_SUMMARY = "p.gpc"

    // Lista de miniaturas de páginas dentro do detalhe da galeria
    const val GALLERY_PAGE_LINKS = "#gdt a[href*='/s/']"
    const val GALLERY_PAGE_IMG = "img"
    const val GALLERY_PAGE_STYLE_DIV = "div[style]"

    // Página individual do leitor (/s/{token}/{gid}-{page})
    const val READER_MAIN_IMAGE = "img#img"
    const val READER_ORIGINAL_LINK = "#i6 a[href*='fullimg'], #i7 a[href*='fullimg']"
    const val READER_LOADFAIL_LINK = "#loadfail[onclick]"

    // Sessão logada (cabeçalho do E-Hentai/ExHentai)
    const val ACCOUNT_NAME_LINK =
        "#user a[href*='act=UserCP'], #user a[href*='showuser'], a[href*='act=UserCP']"

    // Expressões regulares auxiliares
    val GALLERY_URL_REGEX = Regex("""/g/(\d+)/([0-9a-fA-F]+)""")
    val PAGE_URL_REGEX = Regex("""/s/([0-9a-fA-F]+)/(\d+)-(\d+)""")
    val CSS_URL_REGEX = Regex("""url\(['"]?([^'")]+)['"]?\)""")
    val BG_POSITION_REGEX = Regex("""(-?\d+)px\s+(-?\d+)px""")
    val NUMBER_REGEX = Regex("""([\d,]+)""")
    val FLOAT_REGEX = Regex("""(\d+(?:\.\d+)?)""")
    val PAGES_COUNT_REGEX = Regex("""([\d,]+)\s+pages?""", RegexOption.IGNORE_CASE)
    val TOTAL_IMAGES_REGEX = Regex("""of\s+([\d,]+)\s+images?""", RegexOption.IGNORE_CASE)
    val RELOAD_KEY_REGEX = Regex("""nl\(['"]([^'"]+)['"]\)""")
}
