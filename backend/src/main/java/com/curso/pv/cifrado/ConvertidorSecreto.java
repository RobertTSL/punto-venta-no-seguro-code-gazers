package com.curso.pv.cifrado;

import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

@Converter
@Component
public class ConvertidorSecreto extends ConvertidorCifrado {

    public ConvertidorSecreto(ServicioCifrado cifrado) {
        super(cifrado, ContextosCifrado.SECRETO);
    }
}
