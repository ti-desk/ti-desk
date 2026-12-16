package mx.edu.tidesk.ti_desk.ticket.evento;

import mx.edu.tidesk.ti_desk.usuario.Usuario;

/**
 * Datos de contacto de una persona involucrada en el ticket (solicitante o técnico).
 *
 * @param id     id del usuario
 * @param nombre nombre para el saludo del correo
 * @param email  correo institucional del destinatario
 */
public record ParticipanteTicket(Long id, String nombre, String email) {

    /**
     * Copia los datos del usuario; devuelve null si no hay usuario (por ejemplo, sin técnico).
     */
    public static ParticipanteTicket desde(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return new ParticipanteTicket(usuario.getId(), usuario.getNombre(), usuario.getEmail());
    }
}
