package br.com.bicoja.users.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank(message = "Informe seu nome")
        @Size(max = 120)
        String name,

        @NotBlank(message = "Informe seu CPF")
        String cpf,

        @NotNull(message = "Informe sua data de nascimento")
        LocalDate birthDate,

        @NotBlank(message = "Informe seu telefone")
        @Size(max = 20)
        String phone,

        @NotBlank(message = "Informe seu e-mail")
        @Email(message = "E-mail inválido")
        @Size(max = 160)
        String email,

        @NotBlank(message = "Crie uma senha")
        @Size(min = 8, max = 72, message = "A senha precisa ter pelo menos 8 caracteres")
        String password,

        @NotNull(message = "Informe seu endereço")
        @Valid
        AddressDto address) { }
