package com.fcc.reco.data

import com.fcc.reco.data.model.Categoria

/** Modelo del catálogo con su precio de referencia (sirve para validar el precio al publicar). */
data class ModeloCatalogo(
    val categoria: Categoria,
    val marca: String,
    val modelo: String,
    val anio: Int,
    val precioReferencia: Int,
    val almacenamientos: List<String>,
    val rams: List<String>,
    val colores: List<String>,
    val procesador: String?,
    val pantalla: String?
) {
    val titulo: String get() = "$modelo · $anio"
}

// Generado por scripts/seed_catalogo.py a partir de scripts/catalogo/productos.json: no editar a mano.

/** 48 modelos (8 por categoría), los mismos de la tabla `modelos` que carga el seed. */
object CatalogoModelos {

    private fun m(
        c: Categoria, marca: String, modelo: String, anio: Int, ref: Int,
        alm: List<String>, ram: List<String>, colores: List<String>, proc: String?, pant: String?
    ) = ModeloCatalogo(c, marca, modelo, anio, ref, alm, ram, colores, proc, pant)

    val modelos: List<ModeloCatalogo> = listOf(
        m(Categoria.LAPTOPS, "Apple", "MacBook Air M1", 2020, 10500, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Gris espacial", "Plata", "Oro"), "Apple M1", "13.3\""),
        m(Categoria.LAPTOPS, "Apple", "MacBook Air M2", 2022, 19000, listOf("256 GB", "512 GB", "1 TB"), listOf("8 GB", "16 GB", "24 GB"), listOf("Medianoche", "Blanco estelar", "Gris espacial", "Plata"), "Apple M2", "13.6\""),
        m(Categoria.LAPTOPS, "Apple", "MacBook Pro 13 M1", 2020, 15000, listOf("256 GB", "512 GB", "1 TB"), listOf("8 GB", "16 GB"), listOf("Gris espacial", "Plata"), "Apple M1", "13.3\""),
        m(Categoria.LAPTOPS, "Lenovo", "IdeaPad 3 Ryzen 5", 2022, 7500, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Plata", "Gris", "Azul"), "Ryzen 5 5500U", "15.6\""),
        m(Categoria.LAPTOPS, "HP", "Pavilion 15", 2020, 10500, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Plata", "Azul", "Blanco"), "Core i5-1035G1", "15.6\""),
        m(Categoria.LAPTOPS, "Dell", "Inspiron 15", 2020, 9500, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Negro", "Plata"), "Ryzen 5 3450U", "15.6\""),
        m(Categoria.LAPTOPS, "ASUS", "VivoBook 15", 2022, 11500, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Gris", "Plata", "Azul"), "Core i5-1235U", "15.6\""),
        m(Categoria.LAPTOPS, "Acer", "Aspire 5", 2018, 8000, listOf("256 GB", "512 GB"), listOf("8 GB", "16 GB"), listOf("Negro", "Plata"), "Core i5-8250U", "15.6\""),
        m(Categoria.CELULARES, "Apple", "iPhone 11", 2019, 7000, listOf("64 GB", "128 GB", "256 GB"), listOf("4 GB"), listOf("Rojo", "Negro", "Blanco", "Morado", "Verde", "Amarillo"), "A13 Bionic", "6.1\""),
        m(Categoria.CELULARES, "Apple", "iPhone 12", 2020, 10000, listOf("64 GB", "128 GB", "256 GB"), listOf("4 GB"), listOf("Azul", "Negro", "Blanco", "Rojo", "Verde", "Morado"), "A14 Bionic", "6.1\""),
        m(Categoria.CELULARES, "Apple", "iPhone 13", 2021, 12500, listOf("128 GB", "256 GB", "512 GB"), listOf("4 GB"), listOf("Blanco", "Negro", "Azul", "Rosa", "Rojo", "Verde"), "A15 Bionic", "6.1\""),
        m(Categoria.CELULARES, "Apple", "iPhone 14", 2022, 14000, listOf("128 GB", "256 GB", "512 GB"), listOf("6 GB"), listOf("Azul", "Negro", "Blanco", "Morado", "Rojo", "Amarillo"), "A15 Bionic", "6.1\""),
        m(Categoria.CELULARES, "Samsung", "Galaxy S21", 2021, 9000, listOf("128 GB", "256 GB"), listOf("8 GB"), listOf("Violeta", "Gris", "Blanco", "Rosa"), "Exynos 2100", "6.2\""),
        m(Categoria.CELULARES, "Samsung", "Galaxy A54", 2023, 6500, listOf("128 GB", "256 GB"), listOf("6 GB", "8 GB"), listOf("Blanco", "Negro", "Verde lima", "Violeta"), "Exynos 1380", "6.4\""),
        m(Categoria.CELULARES, "Xiaomi", "Redmi Note 12", 2023, 4000, listOf("128 GB", "256 GB"), listOf("4 GB", "6 GB", "8 GB"), listOf("Azul", "Gris", "Verde"), "Snapdragon 685", "6.67\""),
        m(Categoria.CELULARES, "Motorola", "Moto G84", 2023, 6000, listOf("256 GB"), listOf("8 GB", "12 GB"), listOf("Magenta", "Azul", "Negro"), "Snapdragon 695", "6.55\""),
        m(Categoria.TABLETS, "Apple", "iPad 9.ª gen", 2021, 6500, listOf("64 GB", "256 GB"), listOf("3 GB"), listOf("Gris espacial", "Plata"), "A13 Bionic", "10.2\""),
        m(Categoria.TABLETS, "Apple", "iPad 10.ª gen", 2022, 8500, listOf("64 GB", "256 GB"), listOf("4 GB"), listOf("Rosa", "Azul", "Amarillo", "Plata"), "A14 Bionic", "10.9\""),
        m(Categoria.TABLETS, "Apple", "iPad Air 4", 2020, 10500, listOf("64 GB", "256 GB"), listOf("4 GB"), listOf("Azul cielo", "Gris espacial", "Plata", "Verde", "Oro rosa"), "A14 Bionic", "10.9\""),
        m(Categoria.TABLETS, "Apple", "iPad mini 6", 2021, 10500, listOf("64 GB", "256 GB"), listOf("4 GB"), listOf("Gris espacial", "Rosa", "Morado", "Blanco estelar"), "A15 Bionic", "8.3\""),
        m(Categoria.TABLETS, "Samsung", "Galaxy Tab A8", 2022, 4000, listOf("32 GB", "64 GB", "128 GB"), listOf("3 GB", "4 GB"), listOf("Gris", "Plata", "Rosa"), "Unisoc T618", "10.5\""),
        m(Categoria.TABLETS, "Samsung", "Galaxy Tab S6 Lite", 2020, 6500, listOf("64 GB", "128 GB"), listOf("4 GB"), listOf("Gris", "Azul", "Rosa"), "Exynos 9611", "10.4\""),
        m(Categoria.TABLETS, "Xiaomi", "Pad 6", 2023, 7500, listOf("128 GB", "256 GB"), listOf("6 GB", "8 GB"), listOf("Negro", "Azul", "Dorado"), "Snapdragon 870", "11\""),
        m(Categoria.TABLETS, "Lenovo", "Tab M10 FHD Plus", 2020, 3500, listOf("32 GB", "64 GB", "128 GB"), listOf("2 GB", "3 GB", "4 GB"), listOf("Gris"), "Helio P22T", "10.3\""),
        m(Categoria.AUDIO, "Apple", "AirPods 2", 2019, 2600, emptyList(), emptyList(), listOf("Blanco"), "In-ear inalámbricos", null),
        m(Categoria.AUDIO, "Apple", "AirPods Pro", 2019, 3500, emptyList(), emptyList(), listOf("Blanco"), "In-ear con cancelación de ruido", null),
        m(Categoria.AUDIO, "Samsung", "Galaxy Buds2", 2021, 2200, emptyList(), emptyList(), listOf("Verde oliva", "Grafito", "Blanco", "Lavanda"), "In-ear con cancelación de ruido", null),
        m(Categoria.AUDIO, "Sony", "WH-1000XM4", 2020, 5500, emptyList(), emptyList(), listOf("Negro", "Plata", "Azul"), "Over-ear con cancelación de ruido", null),
        m(Categoria.AUDIO, "JBL", "Flip 5", 2019, 2200, emptyList(), emptyList(), listOf("Gris", "Negro", "Azul", "Rojo"), "Bocina Bluetooth portátil", null),
        m(Categoria.AUDIO, "JBL", "Tune 510BT", 2021, 900, emptyList(), emptyList(), listOf("Azul", "Negro", "Blanco", "Rosa"), "On-ear inalámbricos", null),
        m(Categoria.AUDIO, "Beats", "Studio3 Wireless", 2017, 5000, emptyList(), emptyList(), listOf("Negro", "Rojo", "Blanco", "Azul"), "Over-ear con cancelación de ruido", null),
        m(Categoria.AUDIO, "Bose", "QuietComfort 45", 2021, 5500, emptyList(), emptyList(), listOf("Negro", "Blanco"), "Over-ear con cancelación de ruido", null),
        m(Categoria.GAMING, "Nintendo", "Switch", 2017, 5500, listOf("32 GB"), emptyList(), listOf("Neón", "Gris"), "Consola híbrida", "6.2\""),
        m(Categoria.GAMING, "Nintendo", "Switch OLED", 2021, 7500, listOf("64 GB"), emptyList(), listOf("Blanco", "Neón"), "Consola híbrida", "7\""),
        m(Categoria.GAMING, "Sony", "PlayStation 4", 2013, 4500, listOf("500 GB", "1 TB"), emptyList(), listOf("Negro", "Blanco"), "Consola de sobremesa", null),
        m(Categoria.GAMING, "Sony", "PlayStation 5", 2020, 10500, listOf("825 GB"), emptyList(), listOf("Blanco"), "Consola de sobremesa", null),
        m(Categoria.GAMING, "Microsoft", "Xbox Series S", 2020, 6000, listOf("512 GB", "1 TB"), emptyList(), listOf("Blanco", "Negro"), "Consola de sobremesa", null),
        m(Categoria.GAMING, "Sony", "DualSense", 2020, 1500, emptyList(), emptyList(), listOf("Blanco", "Negro", "Rojo", "Azul"), "Control inalámbrico", null),
        m(Categoria.GAMING, "Microsoft", "Control inalámbrico Xbox One", 2016, 1100, emptyList(), emptyList(), listOf("Negro", "Blanco"), "Control inalámbrico", null),
        m(Categoria.GAMING, "Valve", "Steam Deck", 2022, 11000, listOf("64 GB", "256 GB", "512 GB"), listOf("16 GB"), listOf("Negro"), "Consola portátil", "7\""),
        m(Categoria.CALCULADORAS, "Casio", "fx-991LA CW", 2022, 650, emptyList(), emptyList(), listOf("Negro", "Rosa"), "Científica", "Alta resolución"),
        m(Categoria.CALCULADORAS, "Casio", "fx-991EX ClassWiz", 2015, 600, emptyList(), emptyList(), listOf("Negro"), "Científica", "Alta resolución"),
        m(Categoria.CALCULADORAS, "Casio", "fx-570ES Plus", 2012, 450, emptyList(), emptyList(), listOf("Plata", "Negro"), "Científica", "Natural-V.P.A.M."),
        m(Categoria.CALCULADORAS, "Casio", "fx-82MS", 2005, 250, emptyList(), emptyList(), listOf("Negro"), "Científica", "Dos líneas"),
        m(Categoria.CALCULADORAS, "Texas Instruments", "TI-84 Plus", 2004, 1800, emptyList(), emptyList(), listOf("Negro", "Azul"), "Graficadora", "96 × 64 px"),
        m(Categoria.CALCULADORAS, "Texas Instruments", "TI-Nspire CX", 2011, 2800, emptyList(), emptyList(), listOf("Negro", "Blanco"), "Graficadora", "320 × 240 px a color"),
        m(Categoria.CALCULADORAS, "HP", "Prime G2", 2018, 3000, emptyList(), emptyList(), listOf("Negro"), "Graficadora táctil", "320 × 240 px a color"),
        m(Categoria.CALCULADORAS, "Casio", "fx-9860GIII", 2020, 2200, emptyList(), emptyList(), listOf("Blanco", "Negro"), "Graficadora", "128 × 64 px")
    )

    fun deCategoria(c: Categoria) = modelos.filter { it.categoria == c }

    fun buscar(marca: String, modelo: String) = modelos.firstOrNull { it.marca == marca && it.modelo == modelo }
}
