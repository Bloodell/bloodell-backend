# language: pt
Funcionalidade: Alocação de hemocomponentes com validação de elegibilidade

  Cenário: Descartar bolsa vencida e alocar próxima bolsa disponível e válida
    Dado que existe a requisição sintética "REQ-1001" com status "NA_FILA" pedindo 1 "CONCENTRADO_HEMACIAS" tipo "O+"
    E existem no estoque do hemocentro "HEM-01" as bolsas sintéticas (tipo "O+", "CONCENTRADO_HEMACIAS"):
      | codigo   | estado     | validade   |
      | BLS-0001 | DISPONIVEL | 2026-11-20 |
      | BLS-0002 | DISPONIVEL | 2026-12-10 |
    E a data atual do sistema é "2026-11-24"
    Quando o operador solicita o processamento da requisição "REQ-1001"
    Então a alocação deve ser "CONFIRMADA" contendo apenas "BLS-0002"
    E o estado de "BLS-0002" deve passar para "ALOCADA" com registro de rastreabilidade vinculado à "REQ-1001"
