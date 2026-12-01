package es.unizar.ghostmark.backend.aviso;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AvisosConfig {

    @Bean
    EnviadorAvisos enviadorAvisos(@Value("${AVISOS_SIMULADOS:false}") boolean simulados,
            @Value("${EXPO_ACCESS_TOKEN:}") String clave, DispositivoRepository dispositivos) {
        if (simulados) {
            return new EnviadorSimulado();
        }
        return new EnviadorExpo(EnviadorExpo.API_EXPO, clave, dispositivos::borrarToken);
    }
}
