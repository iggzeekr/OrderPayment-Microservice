# Microservices Architecture - Spring Boot Saga Pattern + JWT Security + Redis + JPA +PostgreSQL

Bu proje, **microservice mimarisi** kullanılarak geliştirilmiş bir Spring Boot uygulamasıdır. Saga Pattern, JWT Security ve Redis entegrasyonu içerir.

## 🏗️ Mimari Yapı

| Servis | Port | Açıklama |
|--------|------|----------|
| **Eureka Server** | 8761 | Service Discovery |
| **API Gateway** | 8080 | Giriş noktası, JWT doğrulama |
| **Auth Service** | 8081 | Kullanıcı kaydı, girişi, JWT token |
| **Order Service** | 8082 | Sipariş yönetimi |
| **Payment Service** | 8083 | Ödeme işlemleri |
| **Inventory Service** | 8084 | Stok yönetimi |
| **Saga Orchestrator** | 8085 | Saga pattern orchestrator |

## 🛠️ Teknolojiler

- **Spring Boot 3.2.0** - Ana framework
- **Spring Cloud 2023.0.0** - Eureka, Gateway, OpenFeign
- **Spring Security + JWT** - Kimlik doğrulama
- **Redis** - Token storage ve blacklist
- **PostgreSQL** - Her servis için ayrı veritabanı
- **JPA/Hibernate** - ORM
- **JUnit 5** - Unit test framework
- **Mockito** - Mocking framework
- **Maven** - Bağımlılık yönetimi

## 🚀 Kurulum ve Çalıştırma

### Gereksinimler

- Java 17+
- Maven 3.6+
- PostgreSQL (localhost:5432)
- Redis (localhost:6379)

### 1. PostgreSQL ve Redis'i Başlatın

**Docker Compose ile:**
```bash
docker-compose up -d postgres redis
```

**Manuel olarak:**
```bash
# PostgreSQL
docker run -d -p 5432:5432 \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=postgres \
  postgres:15-alpine

# Database'leri oluşturun
docker exec -it <postgres-container-id> psql -U postgres -c "CREATE DATABASE authdb orderdb paymentdb inventorydb sagadb;"

# Redis
docker run -d -p 6379:6379 redis:7-alpine
```

### 2. Servisleri Başlatın

Servisleri **sırayla** başlatın:

```bash
# 1. Eureka Server (İlk başlatılmalı)
cd eureka-server && mvn spring-boot:run

# 2. Auth Service
cd auth-service && mvn spring-boot:run

# 3. Order Service
cd order-service && mvn spring-boot:run

# 4. Payment Service
cd payment-service && mvn spring-boot:run

# 5. Inventory Service
cd inventory-service && mvn spring-boot:run

# 6. Saga Orchestrator Service
cd saga-orchestrator-service && mvn spring-boot:run

# 7. API Gateway (Son başlatılmalı)
cd api-gateway && mvn spring-boot:run
```

✅ **Eureka Dashboard**: http://localhost:8761

## 📡 API Endpoints

Tüm API istekleri **API Gateway (8080)** üzerinden yapılmalıdır.

### Authentication

```http
POST /api/auth/register
POST /api/auth/login
POST /api/auth/logout
```

### Orders

```http
POST /api/orders
GET /api/orders/{id}
GET /api/orders/user/{userId}
```

### Payments

```http
POST /api/payments/process
```

### Inventory

```http
POST /api/inventory
PUT /api/inventory/{productId}/update
```

### Saga Orchestrator

```http
POST /api/saga/execute
```

Detaylı API dokümantasyonu için `README-MICROSERVICES.md` dosyasına bakın.

## 🔄 Saga Pattern

Saga Pattern, distributed transaction'ları yönetmek için kullanılır. Bu projede **Orchestrator Pattern** kullanılmıştır.

**Saga Akışı:**
1. Order Oluşturma → Order Service
2. Ödeme İşleme → Payment Service
3. Stok Güncelleme → Inventory Service

**Compensation:** Herhangi bir adım başarısız olursa otomatik olarak geri alma işlemi başlar.

## 🔒 Güvenlik

- **JWT Token**: `Bearer <token>` formatında, 24 saat geçerlilik
- **Redis**: Token storage ve blacklist yönetimi
- **Rate Limiting**: 10 request/second

## 🧪 Unit Testler

Proje **JUnit 5** ve **Mockito** kullanarak unit testler içerir.

### Test Yapısı

Testler `src/test/java` klasöründe bulunur:
- `controller/` - Controller testleri
- `service/` - Service testleri
- `saga/` - Saga pattern testleri
- `security/` - Security testleri

### Test Çalıştırma

```bash
# Tüm testleri çalıştır
mvn test

# Belirli bir test sınıfını çalıştır
mvn test -Dtest=UserServiceTest

# Belirli bir test metodunu çalıştır
mvn test -Dtest=UserServiceTest#testRegisterUser_Success
```

### Mockito Kullanımı

Unit testlerde **Mockito** ile bağımlılıklar mock'lanır:

```java
@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private PasswordEncoder passwordEncoder;
    
    @InjectMocks
    private UserService userService;
    
    @Test
    void testRegisterUser_Success() {
        // Given - Mock davranışını tanımla
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword");
        
        // When - Metodu çağır
        User result = userService.registerUser("testuser", "password", "test@example.com");
        
        // Then - Sonuçları doğrula
        assertNotNull(result);
        verify(userRepository, times(1)).save(any(User.class));
    }
}
```

### Mevcut Testler

- ✅ `AuthenticationControllerTest` - Controller testleri
- ✅ `UserServiceTest` - User service testleri
- ✅ `OrderServiceTest` - Order service testleri
- ✅ `SagaOrchestratorTest` - Saga orchestrator testleri
- ✅ `CreateOrderStepTest` - Saga step testleri
- ✅ `JwtTokenProviderTest` - JWT token testleri

### Test Best Practices

1. **AAA Pattern**: Arrange (Given) → Act (When) → Assert (Then)
2. **Mock kullanımı**: Dış bağımlılıklar mock'lanır (Repository, Service, etc.)
3. **Test isimlendirme**: `testMethodName_Scenario_ExpectedResult` formatı
4. **Bağımsızlık**: Testler birbirine bağımlı olmamalı

## 📝 Notlar

- Her servis kendi PostgreSQL veritabanını kullanır:
  - `authdb`, `orderdb`, `paymentdb`, `inventorydb`, `sagadb`
- PostgreSQL bağlantı: `localhost:5432`, kullanıcı: `postgres`, şifre: `postgres`
- Production için PostgreSQL şifresi ve JWT secret key değiştirilmelidir

