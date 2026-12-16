package mx.edu.tidesk.ti_desk.notificacion;

/**
 * Un correo ya redactado, listo para enviarse.
 *
 * @param destinatario dirección del destinatario
 * @param asunto       asunto del mensaje
 * @param cuerpo       texto plano del mensaje
 */
public record Correo(String destinatario, String asunto, String cuerpo) {
}
