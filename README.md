# MarketPlace

Aplicação backend para cadastro de clientes, catálogo de eventos e seleção de assentos. O projeto utiliza Spring Boot, Spring Data REST, MySQL, MongoDB, PostgreSQL e Redis.

## Requisitos

- Java 21
- Docker e Docker Compose
- Git

## 1. Clonar o projeto

```bash
git clone https://github.com/Azevd0/MarketPlace.git
cd MarketPlace
```

## 2. Configurar as variáveis de ambiente

O Docker Compose utiliza variáveis definidas em um arquivo `.env` na raiz do projeto. Crie esse arquivo:

```bash
cat > .env <<'EOF'
MYSQL_DB=registration
MYSQL_ROOT_PWD=root
MYSQL_USR=app
MYSQL_PWD=app

MYSQL_CATALOG_ROOT_PWD=root
MTSQL_CATALOG_DB=catalog
MYSQL_CATALOG_USER=app
MYSQL_CATALOG_PWD=app

PG_DB=ticketing
PG_USER=app
PG_PASSWORD=app
EOF
```

Esses valores são destinados ao ambiente local de desenvolvimento. Não reutilize senhas de desenvolvimento em produção.

## 3. Iniciar os serviços de infraestrutura

Na raiz do projeto, execute:

```bash
docker compose up -d
```

O comando inicia os seguintes serviços:

| Serviço | Porta no host | Finalidade |
|---|---:|---|
| MySQL (Registration) | 3307 | Persistência dos clientes |
| MySQL (Catalog) | 3308 | Persistência dos eventos |
| MongoDB | 27018 | Metadados dos eventos |
| Redis (Catalog) | 6380 | Cache do catálogo |
| PostgreSQL (Ticketing) | 5433 | Persistência de clientes e eventos para ticketing |
| Redis (Ticketing) | 6381 | Locks durante a seleção de assentos |

Confira se os containers estão em execução:

```bash
docker compose ps
```

Para acompanhar os logs:

```bash
docker compose logs -f
```

Os dados são mantidos em volumes Docker. Para parar os serviços sem apagar os dados:

```bash
docker compose down
```

## 4. Iniciar a aplicação

Com os serviços de infraestrutura em execução, inicie o Spring Boot:

```bash
./mvnw spring-boot:run
```

A API ficará disponível em:

```text
http://localhost:8080
```

## 5. Explorando a API com HAL Explorer

A API utiliza **Spring Data REST** para expor os repositórios como recursos REST. Por isso, além de consumir os endpoints diretamente, você pode navegar pelos recursos e descobrir as operações disponíveis usando o **HAL Explorer**.

Abra:

**[http://localhost:8080/explorer](http://localhost:8080/explorer)**

O HAL Explorer apresenta os links publicados pela API. A partir da página inicial, siga os links de `customers`, `events` e `eventMetadata` para navegar pelos recursos. Os links retornados pela própria API são a referência para os caminhos disponíveis.

Os exemplos abaixo utilizam `curl`, mas as mesmas requisições podem ser feitas pelo Postman ou pelo próprio HAL Explorer.

---

# Fluxo de utilização da API

O fluxo básico é:

1. Criar um customer.
2. Criar um event.
3. Criar os metadados do event, incluindo setores e assentos.
4. Selecionar um assento para o customer.

Use os identificadores retornados pelas etapas anteriores nas próximas requisições.

## 6. Criar um customer

Envie uma requisição `POST` para `/customers`:

```bash
curl -i -X POST http://localhost:8080/customers \
  -H "Content-Type: application/json" \
  -H "Accept: application/hal+json" \
  -d '{
    "firstName": "Davyson",
    "lastName": "Azevedo",
    "email": "davyson@example.com",
    "address": {
      "street": "Rua Exemplo",
      "postalCode": "70000-000",
      "city": "Brasília",
      "state": "DF"
    }
  }'
```

O identificador do customer é gerado pela aplicação. Guarde o campo `id` retornado: ele será utilizado no header `X-CUSTOMER-ID` durante a seleção do assento.

A criação do customer também dispara um evento interno que replica seus dados para o contexto de ticketing. Essa atualização é assíncrona; aguarde o processamento antes de tentar selecionar um assento.

## 7. Criar um event

Envie uma requisição `POST` para `/events`:

```bash
curl -i -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -H "Accept: application/hal+json" \
  -d '{
    "title": "Show de Exemplo",
    "date": "2027-06-15T20:00:00Z"
  }'
```

A aplicação gera o identificador do evento. Guarde o `id) retornado. Ele será utilizado para associar os metadados ao evento e, posteriormente, para selecionar um assento.

## 8. Criar os metadados do event

Os metadados são armazenados no MongoDB e são vinculados ao evento pelo campo `eventId`. Use o UUID retornado na criação do evento.

Envie uma requisição `POST` para `/eventMetadata`:

```bash
curl -i -X POST http://localhost:8080/eventMetadata \
  -H "Content-Type: application/json" \
  -H "Accept: application/hal+json" \
  -d '{
    "eventId": "COLE-AQUI-O-UUID-DO-EVENT",
    "eventDescription": "Apresentação musical ao vivo.",
    "technicalRequirements": {
      "minimumAge": 18,
      "doorsOpenAt": "19:00",
      "accessibility": true
    },
    "sectors": [
      {
        "name": "PISTA",
        "price": 120.00
      },
      {
        "name": "VIP",
        "price": 250.00
      }
    ],
    "seats": [
      {
        "code": "A01",
        "sectorName": "PISTA"
      },
      {
        "code": "A02",
        "sectorName": "PISTA"
      },
      {
        "code": "B01",
        "sectorName": "VIP"
      }
    ]
  }'
```

Cada setor possui um nome e um preço. Cada assento possui um código e referencia o setor ao qual pertence por meio de `sectorName`.

### Regras importantes dos metadados

- Os nomes dos setores não podem ser vazios ou duplicados.
- Os códigos dos assentos e os nomes dos setores não podem ser vazios.
- Todo assento precisa referenciar um setor existente.
- Não pode haver códigos de assento duplicados dentro do mesmo setor.
- Depois da criação, a estrutura de setores e assentos não pode ser alterada. Os nomes dos setores e os códigos dos assentos funcionam como identificadores estáveis.

Ao salvar os metadados, a aplicação publica um evento interno `EventUpdated`. O contexto de ticketing consome esse evento de forma assíncrona e cria ou atualiza sua representação do evento, setores e assentos. Aguarde esse processamento antes de selecionar um assento.

## 9. Selecionar um assento

A seleção é feita pelo endpoint:

```text
POST /ticketing/events/{eventId}/seats/select
```

A requisição precisa de:

- `eventId`: UUID do evento criado na etapa 7.
- `X-CUSTOMER-ID`: UUID do customer criado na etapa 6.
- `id`: código do assento definido nos metadados, por exemplo `A01`.

Exemplo:

```bash
curl -i -X POST \
  "http://localhost:8080/ticketing/events/COLE-AQUI-O-UUID-DO-EVENT/seats/select" \
  -H "Content-Type: application/json" \
  -H "X-CUSTOMER-ID: COLE-AQUI-O-UUID-DO-CUSTOMER" \
  -d '{
    "id": "A01"
  }'
```

Uma seleção aceita retorna **HTTP 201 Created**. Se o assento não existir ou já estiver reservado/bloqueado, a API retornará um erro correspondente.

---

## 10. Consultar a vitrine de eventos

Para consultar os eventos disponíveis e seus metadados, utilize:

```bash
curl -H "Accept: application/json" http://localhost:8080/showcase
```

A resposta inclui os dados do evento e, quando os metadados já estiverem associados, sua descrição, requisitos técnicos e assentos agrupados por setor.

## Observações

- A criação de customer e a sincronização de eventos com o contexto de ticketing são processos assíncronos. Não presuma que a réplica estará pronta imediatamente após a resposta HTTP; aguarde o processamento antes de seguir para a seleção.
- O HAL Explorer permite descobrir os links dos repositórios expostos pelo Spring Data REST e navegar pelas representações HAL.
- Os exemplos utilizam dados fictícios e devem ser adaptados ao ambiente local.
