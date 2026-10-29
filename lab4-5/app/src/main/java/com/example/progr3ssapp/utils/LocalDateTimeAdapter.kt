package com.example.progr3ssapp.utils

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * LocalDateTime <-> JSON szöveg (a labor Gson-os adapterének kotlinx.serialization változata,
 * mert a projekt már ezzel (de)szerializál).
 *
 * A backend UTC-ben küldi és várja az időpontokat ("2025-10-26T22:30:00.000Z"), az app viszont
 * a telefon helyi idejével dolgozik, ezért mindkét irányban átváltunk.
 * (Ha csak levágnánk a "Z"-t, a lista 2-3 órával eltolva, UTC-ben mutatná az időket.)
 */
object LocalDateTimeAdapter : KSerializer<LocalDateTime> {

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDateTime {
        val dateString = decoder.decodeString()
        return try {
            // Időzónás érték (pl. "...Z" vagy "...+02:00"): átváltás a telefon időzónájára
            OffsetDateTime.parse(dateString)
                .atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime()
        } catch (e: DateTimeParseException) {
            // Időzóna nélküli érték: változatlanul helyi időnek vesszük
            LocalDateTime.parse(dateString, DateTimeFormatter.ISO_DATE_TIME)
        }
    }

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        // Helyi idő -> UTC, "Z" végződéssel (pl. "2025-10-26T13:00:00Z")
        encoder.encodeString(value.atZone(ZoneId.systemDefault()).toInstant().toString())
    }
}
