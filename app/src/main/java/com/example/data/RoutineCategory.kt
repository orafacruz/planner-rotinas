package com.example.data

data class RoutineCategory(
    val id: String,
    val name: String,
    val colorKey: String = "mint",
    val iconKey: String = "favorite"
) {
    companion object {
        const val ID_HEALTH = "saude"
        const val ID_HOME = "casa"
        const val ID_WORK = "trabalho"

        fun defaultCategories(): List<RoutineCategory> = listOf(
            RoutineCategory(id = ID_HEALTH, name = "Saúde", colorKey = "mint", iconKey = "favorite"),
            RoutineCategory(id = ID_HOME, name = "Casa", colorKey = "amber", iconKey = "home"),
            RoutineCategory(id = ID_WORK, name = "Trabalho", colorKey = "indigo", iconKey = "work")
        )

        fun defaultCategoryForRoutine(routineName: String, fallbackId: String): String {
            return when (routineName.trim().lowercase()) {
                "alongar-se",
                "cerveja",
                "esvaziar a garrafa d'água",
                "exercitar-se",
                "ir à praia" -> ID_HEALTH
                "regar o jardim" -> ID_HOME
                else -> fallbackId
            }
        }
    }
}
