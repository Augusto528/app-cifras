package com.augusto.cifras.domain.model

/** Pasta da biblioteca. Guarda cifras e partituras; [parentId] nulo = pasta da raiz. */
data class Folder(
    val id: String,
    val name: String,
    val parentId: String?,
    val createdAt: Long,
    /** Cor da pasta (ARGB); nula = cor padrão do tema. */
    val color: Long? = null,
    /** Ordem escolhida à mão; pastas com o mesmo número ficam em ordem alfabética. */
    val position: Int = 0,
)

/** Consultas sobre a árvore de pastas, sem acesso ao banco. */
class FolderTree(source: List<Folder>) {
    private val sourceById = source.associateBy { it.id }

    /**
     * Pastas com a pasta de cima corrigida. Mudanças feitas em dois aparelhos podem deixar uma pasta
     * dentro de outra já apagada, ou duas uma dentro da outra; elas voltam para a raiz para não sumir.
     */
    val folders: List<Folder> = source.map { f ->
        if (f.parentId in sourceById && !startsCycle(f)) f else f.copy(parentId = null)
    }
    private val byId = folders.associateBy { it.id }
    private val byParent = folders.groupBy { it.parentId }

    /** Num ciclo, a de menor id vira a raiz (todos os aparelhos escolhem a mesma). */
    private fun startsCycle(folder: Folder): Boolean {
        val seen = LinkedHashSet<String>()
        var current: Folder? = folder
        while (current != null && seen.add(current.id)) current = sourceById[current.parentId]
        return current?.id == folder.id && folder.id == seen.min()
    }

    operator fun get(id: String?): Folder? = id?.let(byId::get)

    /** Subpastas diretas, na ordem escolhida (e depois alfabética). */
    fun children(parentId: String?): List<Folder> =
        byParent[parentId].orEmpty().sortedWith(compareBy({ it.position }, { it.name.lowercase() }))

    /** Caminho da raiz até a pasta (inclusive). Uma pasta que não existe dá caminho vazio. */
    fun path(id: String?): List<Folder> {
        val out = ArrayList<Folder>()
        var current = this[id]
        val seen = HashSet<String>()
        while (current != null && seen.add(current.id)) {
            out += current
            current = this[current.parentId]
        }
        return out.asReversed()
    }

    /** A pasta e todas as que estão dentro dela, em qualquer nível. */
    fun descendants(id: String): Set<String> {
        val out = LinkedHashSet<String>()
        val queue = ArrayDeque(listOf(id))
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            if (out.add(next)) queue.addAll(byParent[next].orEmpty().map { it.id })
        }
        return out
    }

    /** Todas as pastas em ordem de leitura: cada pasta seguida das suas subpastas. */
    fun flattened(): List<Folder> {
        val out = ArrayList<Folder>()
        val seen = HashSet<String>()
        fun visit(parentId: String?) {
            for (f in children(parentId)) if (seen.add(f.id)) { out += f; visit(f.id) }
        }
        visit(null)
        return out
    }

    /** Uma pasta não pode ir para dentro dela mesma nem de uma subpasta sua. */
    fun canMove(folderId: String, targetParentId: String?): Boolean =
        targetParentId == null || targetParentId !in descendants(folderId)

    /** Pasta existente, ou nulo (raiz) se ela não existe mais. */
    fun existing(id: String?): String? = this[id]?.id
}

/** O que está dentro de cada pasta: ids de cifras e de partituras, por id da pasta. */
data class FolderLinks(
    val songs: Map<String, Set<String>> = emptyMap(),
    val scores: Map<String, Set<String>> = emptyMap(),
) {
    fun songsIn(folderId: String): Set<String> = songs[folderId].orEmpty()
    fun scoresIn(folderId: String): Set<String> = scores[folderId].orEmpty()

    /** Pastas onde a cifra está. */
    /** Cifras da pasta e das subpastas dela. */
    fun songsUnder(tree: FolderTree, folderId: String): Set<String> =
        tree.descendants(folderId).flatMapTo(LinkedHashSet()) { songsIn(it) }

    /** Partituras da pasta e das subpastas dela. */
    fun scoresUnder(tree: FolderTree, folderId: String): Set<String> =
        tree.descendants(folderId).flatMapTo(LinkedHashSet()) { scoresIn(it) }

    fun foldersOfSong(songId: String): List<String> = songs.filterValues { songId in it }.keys.toList()
    fun foldersOfScore(scoreId: String): List<String> = scores.filterValues { scoreId in it }.keys.toList()
}
