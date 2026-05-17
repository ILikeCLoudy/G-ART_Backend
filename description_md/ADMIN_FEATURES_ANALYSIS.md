# Admin Features Comprehensive Analysis

**Analysis Date:** 2025-12-12
**Analyzed By:** Claude Code
**Version:** 1.0

---

## Table of Contents

1. [Overview](#overview)
2. [Frontend Admin Features](#frontend-admin-features)
3. [Backend Admin Features](#backend-admin-features)
4. [Security Analysis](#security-analysis)
5. [Frontend-Backend Discrepancies](#frontend-backend-discrepancies)
6. [Recommendations](#recommendations)
7. [File Path Reference](#file-path-reference)

---

## Overview

This document provides a comprehensive analysis of all admin-related features in the Grit project, covering both frontend (Vue.js) and backend (Spring Boot) implementations.

### Quick Summary

**Frontend:**
- Location: `Grit-front-main/src/admin/`
- Pages: 2 (Login, Dashboard)
- Components: 3 (CountryForm, ProductForm, StrategyForm)
- Authentication: JWT-based with auto-refresh

**Backend:**
- Controllers: 6 admin controllers
- Entities: 4 admin-specific entities
- Services: 7 admin services
- Security: JWT authentication on `/api/admin/**` routes

---

## Frontend Admin Features

### 1. Directory Structure

```
Grit-front-main/src/admin/
├── api.ts                          # Admin API wrapper functions
├── components/
│   ├── CountryForm.vue            # Country + Category + Monitoring Source management
│   ├── ProductForm.vue            # Product management with dynamic attributes
│   └── StrategyForm.vue           # Strategy document upload management
└── views/
    ├── LoginView.vue              # Admin login page
    └── Adminboardview.vue         # Admin dashboard with tabs
```

---

### 2. Admin Routes

**File:** `src/router/index.ts`

| Route | Name | Component | Authentication | Description |
|-------|------|-----------|----------------|-------------|
| `/admin/login` | `admin-login` | `LoginView.vue` | No | Admin login page |
| `/admin/dashboard` | `admin-dashboard` | `Adminboardview.vue` | Yes | Admin dashboard with 3 tabs |

**Route Guard Implementation:**
```javascript
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token');
  const isAuthenticated = !!token;

  if (requiresAuth && !isAuthenticated) {
    alert('관리자 로그인이 필요합니다.');
    next({ path: '/admin/login', query: { redirect: to.fullPath } });
  }
  else if (to.path === '/admin/login' && isAuthenticated) {
    next('/admin/dashboard');
  }
  else {
    next();
  }
});
```

---

### 3. Admin Pages

#### 3.1 LoginView (`src/admin/views/LoginView.vue`)

**Features:**
- Administrator login form with username/password
- JWT token-based authentication
- SweetAlert2 modals for success/error messages
- Stores token and username in localStorage
- "온보딩 하기" button to redirect to onboarding flow
- Redirects to `/admin/dashboard` on successful login

**API Call:**
```javascript
POST /api/login
Body: { username, password }
Response: { token, username }
```

**Visual Design:**
- Dark theme with gradient background
- Centered login form
- "Administrator Login" header at top
- Privacy Policy / Terms / Support footer links

---

#### 3.2 Adminboardview (`src/admin/views/Adminboardview.vue`)

**Features:**
- Tab-based admin dashboard with 3 sections:
  1. **국가 관리** (Country Management)
  2. **제품 관리** (Product Management)
  3. **대응 전략 관리** (Strategy Management)
- Logout button (clears token and redirects to login)
- Real-time data refresh on form submissions

**Components Used:**
- `CountryForm.vue`
- `ProductForm.vue`
- `StrategyForm.vue`

**Data Loading:**
```javascript
- loadCountries() // Fetches country list
- loadProducts()  // Fetches product list
```

---

### 4. Admin Components

#### 4.1 CountryForm (`src/admin/components/CountryForm.vue`)

**Layout:**

##### Left Panel: Add New Country
- **Input fields:**
  - Country name (국가명)
  - Country code (국가 코드) - auto-uppercase
  - Product categories (제품 카테고리) - comma-separated input
- Uses **bulk create API** (same as onboarding)

##### Right Panel: Country List with Accordion
- Displays all countries with their monitoring configuration
- **Hierarchical structure:**
  ```
  Country
  └── Category
      └── Monitoring Sources
  ```

**Monitoring Source Management:**
- Each category shows:
  - Category name
  - Number of sources
  - "소스 추가" button to add monitoring sources
- **Monitoring Sources:**
  - Type: URL or PDF
  - Name: Source identifier
  - Value: URL or PDF file
  - Delete button for each source

**Source Types Supported:**
- `url` - Web URL monitoring source
- `pdf` - PDF file upload with FormData

**API Calls:**
```javascript
GET /api/admin/dashboard/countries           // List all countries with sources
POST /countries/bulk                          // Create country + categories
POST /api/admin/dashboard/sources            // Add URL source
POST /api/admin/dashboard/sources/upload     // Upload PDF source
DELETE /api/admin/dashboard/sources/{id}     // Delete source
DELETE /api/admin/dashboard/countries/{id}   // Delete country config
```

**Mock Mode Support:**
- Checks `VITE_USE_MOCK` env variable
- Falls back to localStorage for testing

---

#### 4.2 ProductForm (`src/admin/components/ProductForm.vue`)

**Layout:**

##### Left Panel: Add Individual Product
- **Input fields:**
  - Country (dropdown: 대한민국, 일본, 미국)
  - Country code (국가 코드)
  - Product name (제품명)
  - Category/Type (카테고리)
  - Price (숫자 입력, 2 decimal places)
  - Currency (dropdown: KRW, JPY, USD)
  - Nicotine (DECIMAL 4,2)
  - Tar (DECIMAL 4,2)
  - Notes (textarea)

- **Dynamic Attributes:**
  - Currency, cigar_type, nicotine, tar, notes
  - Stored as `attributes[]` array in payload

##### Right Panel: Bulk Upload (UI Only - NOT IMPLEMENTED)
- File upload interface for CSV/Excel
- Format guide:
  - Column order: 국가코드, 국가명, 브랜드, 제품명, 카테고리, 가격, 통화, 비고
  - Domain: "일반" or "전자담배"
  - First row as header

##### Bottom Panel: Product List
- **Accordion by country** with expand/collapse
- Each country shows:
  - Country flag code
  - Product count
  - Unique categories
- **Product cards** display:
  - Category badge
  - Product name
  - Country
  - Price (formatted with currency)
  - Notes
  - Delete button

**API Calls:**
```javascript
POST /api/products                // Create product
GET /api/products                 // List products
```

**TypeScript Types:**
```typescript
ProductCreatePayload {
  productName: string
  countryName: string
  countryCode: string
  categoryName: string
  price: number
  attributes?: ProductAttribute[]
}

ProductAttribute {
  name: string
  label?: string | null
  value: string
}
```

---

#### 4.3 StrategyForm (`src/admin/components/StrategyForm.vue`)

**Layout:**

##### Left Panel: Upload Strategy Document
- **Input fields:**
  - Document title (required)
  - PDF file upload (required)
- File validation: Only PDF files accepted
- Upload button with loading state
- Form auto-clears on successful upload

##### Right Panel: Strategy Document List
- Displays all uploaded strategy documents
- Each document shows:
  - 📄 Document icon
  - Title
  - File name (badge)
  - Upload timestamp (YYYY-MM-DD HH:mm)
  - Delete button (with confirmation)
- Refresh button
- Empty state with helpful message

**API Calls:**
```javascript
GET /api/admin/strategies              // List all strategies
POST /api/admin/strategies/upload      // Upload strategy PDF
DELETE /api/admin/strategies/{id}      // Delete strategy
```

**Upload Implementation:**
```javascript
const formData = new FormData()
formData.append('file', newStrategy.file)
formData.append('title', newStrategy.title.trim())

await api.post('/admin/strategies/upload', formData, {
  headers: { 'Content-Type': 'multipart/form-data' }
})
```

---

### 5. Admin API Layer

**File:** `src/admin/api.ts`

#### API Functions:

**Country Management:**
```typescript
createCountriesBulk(payload: CountryCreatePayload[]): Promise<void>
listCountries(): Promise<CountryResponse[]>
```

**Product Management:**
```typescript
createProduct(payload: ProductCreatePayload): Promise<number>
listProducts(): Promise<ProductResponse[]>
```

**Mock Mode:**
- Controlled by `VITE_USE_MOCK` environment variable
- Uses localStorage for data persistence in mock mode
- Provides identical interface for testing without backend

---

### 6. Authentication & Authorization

#### 6.1 Authentication Flow

**Login Process:**
1. User submits username/password at `/admin/login`
2. POST to `/api/login` endpoint
3. Backend returns JWT token
4. Token stored in localStorage (`token`, `username`)
5. Redirect to `/admin/dashboard`

#### 6.2 Token Management

**File:** `src/utils/token-refresh.ts`

**Features:**
- JWT token expiration parsing
- Token validation on app init
- Auto-refresh 5 minutes before expiration
- Periodic token check (every 1 minute)
- Auto-logout on token expiration (admin pages only)

**Functions:**
```javascript
isTokenExpired(token): boolean
refreshTokenIfNeeded(): Promise<void>
initTokenCheck(): void
```

#### 6.3 Axios Interceptors

**File:** `src/axios.ts`

**Request Interceptor:**
```javascript
// Only attach token to /admin/* requests
if (config.url?.startsWith('/admin')) {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  } else {
    return Promise.reject(new Error('No token available'));
  }
}
```

**Response Interceptor:**
```javascript
// 401 errors on admin routes → logout
if (error.response.status === 401 && error.config.url.startsWith('/admin')) {
  localStorage.removeItem('token');
  localStorage.removeItem('username');
  alert('로그인이 만료되었습니다. 다시 로그인해주세요.');
  window.location.href = '/admin/login';
}
```

---

### 7. State Management

#### Global State
- **App.vue:** `showAdminUI` computed property
  - Checks if route path starts with `/admin`
  - Controls header visibility and layout

#### Local State
- **Adminboardview:**
  - Active tab state (`countries`, `products`, `strategies`)
  - Countries/products list cache
- **Each Form Component:**
  - Form input state
  - Loading states
  - Feedback/toast messages

---

### 8. UI/UX Features

#### Design System
- **Dark theme** with gradient backgrounds
- **Glass-morphism** effects (backdrop blur, transparency)
- **Grid overlay** for depth
- **Tab navigation** with active state gradients
- **Toast notifications** for user feedback
- **Modal dialogs** (SweetAlert2) for confirmations

#### Responsive Design
- Mobile-friendly layouts
- Collapsible accordion sections
- Touch-friendly buttons
- Adaptive grid layouts

#### Accessibility
- Clear labels for all inputs
- Placeholder text guidance
- Error/success feedback
- Loading states during async operations

---

## Backend Admin Features

### 1. Admin Controllers (6 Controllers)

#### 1.1 AdminTestController (`/api/admin/test`)

**File:** `src/main/java/com/airegtracer/app/controller/AdminTestController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/admin/test/fastapi-test` | Manual trigger for FastAPI test endpoints | Required |

**Functionality:**
- Manually triggers FastAPI monitoring and report test endpoints without waiting for scheduler
- Calls `FastAPITestScheduler.testManualCall()`
- Development/testing environment only

---

#### 1.2 MonitoringMappingController (`/api/admin/monitoring-mappings`)

**File:** `src/main/java/com/airegtracer/app/controller/MonitoringMappingController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| GET | `/api/admin/monitoring-mappings` | Get all monitoring mappings (active + inactive) | Required |
| GET | `/api/admin/monitoring-mappings/active` | Get active mappings only | Required |
| POST | `/api/admin/monitoring-mappings` | Create new country × category mapping | Required |
| PATCH | `/api/admin/monitoring-mappings/{id}/toggle` | Toggle active/inactive status | Required |
| DELETE | `/api/admin/monitoring-mappings/{id}` | Delete mapping | Required |

**Functionality:**
- Manages which country × category combinations are monitored
- Soft delete support (toggle active/inactive)
- Dashboard whitelist management

**DTO:**
```java
CountryCategoryMappingDTO {
  Long id
  String country
  String productCategory
  Boolean isActive
  LocalDateTime createdAt
  LocalDateTime updatedAt
}
```

---

#### 1.3 WhitelistController (`/api/admin/whitelist`)

**File:** `src/main/java/com/airegtracer/app/controller/WhitelistController.java`

**Endpoints:**

**Country Whitelist:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/admin/whitelist/countries` | Add allowed country | Required |
| GET | `/api/admin/whitelist/countries` | Get allowed countries | Required |
| DELETE | `/api/admin/whitelist/countries/{id}` | Remove allowed country | Required |

**Category Whitelist:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/admin/whitelist/categories` | Add allowed category | Required |
| GET | `/api/admin/whitelist/categories` | Get allowed categories | Required |
| DELETE | `/api/admin/whitelist/categories/{id}` | Remove allowed category | Required |

**Functionality:**
- Redis data validation whitelist
- Hard validation strategy: Only whitelisted countries/categories are accepted from FastAPI
- Security layer for data ingestion
- Used by `RedisRegulationConsumerService` for validation

**DTOs:**
```java
WhitelistDTO {
  AddCountryRequest { String country_name }
  CountryResponse { Long id, String country_name, LocalDateTime created_at }

  AddCategoryRequest { String category_name }
  CategoryResponse { Long id, String category_name, LocalDateTime created_at }
}
```

---

#### 1.4 MonitoringController (`/api/admin/dashboard`)

**File:** `src/main/java/com/airegtracer/app/controller/MonitoringController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| GET | `/api/admin/dashboard/countries` | Get full monitoring structure (Country → Category → Sources) | Required |
| POST | `/api/admin/dashboard/sources` | Add monitoring source (URL/PDF/RSS/API) | Required |
| POST | `/api/admin/dashboard/sources/upload` | Upload PDF monitoring source | Required |
| DELETE | `/api/admin/dashboard/sources/{id}` | Delete monitoring source | Required |
| DELETE | `/api/admin/dashboard/countries/{countryId}` | Delete all monitoring settings for a country | Required |

**Functionality:**
- AI monitoring source management
- Supports URL, PDF, RSS, API source types
- FastAPI synchronization for MongoDB
- PDF file upload and embedding

**Source Types Enum:**
```java
enum MonitoringSourceType {
  URL,   // Web URL monitoring
  PDF,   // PDF file upload
  RSS,   // RSS feed
  API    // External API
}
```

**DTOs:**
```java
MonitoringDTO {
  SourceCreate { Long countryId, Long categoryId, String type, String name, String value }
  SourceResponse { Long id, String type, String name, String value }
  CategoryResponse { Long monitoringCcId, Long categoryId, String categoryName, List<SourceResponse> sources }
  CountryResponse { Long countryId, String countryName, String countryCode, List<CategoryResponse> categories }
}
```

**PDF Upload Details:**
- File naming pattern: `{countryCode}_{category}_{UUID}_{filename}.pdf`
- Storage location: `uploads/` directory
- Synchronizes with FastAPI MongoDB for embedding generation

---

#### 1.5 CountryController (`/api/countries`)

**File:** `src/main/java/com/airegtracer/app/controller/CountryController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/countries` | Create new country | **NONE** ⚠️ |
| POST | `/api/countries/bulk` | Bulk create countries | **NONE** ⚠️ |
| GET | `/api/countries` | List all countries | None |
| GET | `/api/countries/{id}` | Get country by ID | None |
| DELETE | `/api/countries/{id}` | Delete country by ID | **NONE** ⚠️ |

**Functionality:**
- Country CRUD operations
- Onboarding support (bulk creation)
- Integration with FastAPI for MongoDB synchronization
- Cascade delete validation (checks for related products/regulations)

**DTOs:**
```java
CountryDTO {
  Create { String country, String code, List<String> categories, Boolean completed }
  Response { Long id, String country, String code, LocalDateTime createdAt }
}
```

**⚠️ Security Issue:** These endpoints are NOT protected by authentication!

---

#### 1.6 ProductController (`/api/products`)

**File:** `src/main/java/com/airegtracer/app/controller/ProductController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/products` | Create product (dynamic attributes) | **NONE** ⚠️ |
| GET | `/api/products` | List all products | None |
| GET | `/api/products/{id}` | Get product by ID | None |
| PUT | `/api/products/{id}` | Update product | **NONE** ⚠️ |
| DELETE | `/api/products/{id}` | Delete product | **NONE** ⚠️ |

**Functionality:**
- Product management with dynamic attribute support
- Uses JdbcTemplate for dynamic SQL generation
- FastAPI synchronization
- Runtime schema modification via `AttributeEntity`

**⚠️ Security Issue:** These endpoints are NOT protected by authentication!

---

### 2. Admin Services (7 Services)

#### 2.1 WhitelistService

**File:** `src/main/java/com/airegtracer/app/service/WhitelistService.java`

**Functions:**
```java
void addAllowedCountry(AddCountryRequest)
List<CountryResponse> getAllowedCountries()
void removeAllowedCountry(Long id)

void addAllowedCategory(AddCategoryRequest)
List<CategoryResponse> getAllowedCategories()
void removeAllowedCategory(Long id)
```

**Key Features:**
- Duplicate checking
- Transactional operations
- Used by RedisRegulationConsumerService for validation

---

#### 2.2 MonitoringMappingService

**File:** `src/main/java/com/airegtracer/app/service/MonitoringMappingService.java`

**Functions:**
```java
List<CountryCategoryMappingDTO> getAllMappings()
List<CountryCategoryMappingDTO> getActiveMappings()
CountryCategoryMappingDTO createMapping(CountryEntity, ProductCategoryEntity)
CountryCategoryMappingDTO toggleMapping(Long id)
void deleteMapping(Long id)
```

**Key Features:**
- Fetch join for N+1 prevention
- Business logic for dashboard whitelist
- JPA Auditing support (created_at, updated_at)

---

#### 2.3 MonitoringService

**File:** `src/main/java/com/airegtracer/app/service/MonitoringService.java`

**Functions:**
```java
void addSource(SourceCreate)
void addPdfSource(Long countryId, Long categoryId, String name, MultipartFile file)
void deleteSource(Long id)
void deleteCountryConfig(Long countryId)
List<CountryResponse> listAll()
```

**Key Features:**
- PDF file upload and storage
- FastAPI synchronization for MongoDB
- Upsert logic for country-category mappings
- File naming: `{countryCode}_{category}_{UUID}_{filename}.pdf`

---

#### 2.4 CountryService

**File:** `src/main/java/com/airegtracer/app/service/CountryService.java`

**Functions:**
```java
void onboardingUpsert(List<Create>) // Bulk upsert for onboarding
Response create(Create)
void bulkCreate(List<Create>)
List<Response> list()
CountryEntity findByCountry(String)
CountryEntity findById(Long)
Response update(Long id, Create)
void delete(Long id)
```

**Key Features:**
- Onboarding support (completed flag)
- FastAPI MongoDB synchronization
- Cascade delete validation (checks for related products/regulations)
- Upsert pattern for country and category

---

#### 2.5 ProductService

**File:** `src/main/java/com/airegtracer/app/service/ProductService.java`

**Functions:**
```java
Long create(ProductCreatePayload)
ProductResponse findById(Long)
List<ProductResponse> findAll()
Long update(Long id, ProductCreatePayload)
void delete(Long id)
```

**Key Features:**
- **Dynamic schema support** - Uses JdbcTemplate for runtime column generation
- SQL injection prevention (attribute name validation: `^[a-zA-Z_][a-zA-Z0-9_]*$`)
- Dynamic INSERT/UPDATE/SELECT queries based on AttributeEntity metadata
- FastAPI MongoDB synchronization

**Dynamic Attribute System:**
```java
// Attribute name validation
Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$")

// Runtime SQL generation
INSERT INTO product (product_name, country_id, category_id, price, {dynamicColumns})
VALUES (?, ?, ?, ?, {dynamicValues})
```

---

#### 2.6 AttributeService (Admin utility)

**Functions:**
- `addAttributes()` - Add dynamic attributes (columns) to Product table
- `list()` - List all registered attributes

---

#### 2.7 FastAPITestScheduler (Admin utility)

**Functions:**
- `testManualCall()` - Manually trigger FastAPI test endpoints

---

### 3. Admin Entities (4 Entities)

#### 3.1 AllowedCountryEntity (`allowed_country` table)

**File:** `src/main/java/com/airegtracer/app/entity/AllowedCountryEntity.java`

```java
@Entity
@Table(name = "allowed_country")
public class AllowedCountryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    @Index
    private String countryName;

    private LocalDateTime createdAt;
}
```

**Purpose:** Whitelist for Redis data validation

---

#### 3.2 AllowedCategoryEntity (`allowed_category` table)

**File:** `src/main/java/com/airegtracer/app/entity/AllowedCategoryEntity.java`

```java
@Entity
@Table(name = "allowed_category")
public class AllowedCategoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    @Index
    private String categoryName;

    private LocalDateTime createdAt;
}
```

**Purpose:** Whitelist for Redis data validation

---

#### 3.3 MonitoringCountryCategoryEntity (`monitoring_country_category` table)

**File:** `src/main/java/com/airegtracer/app/entity/MonitoringCountryCategoryEntity.java`

```java
@Entity
@Table(name = "monitoring_country_category",
       uniqueConstraints = @UniqueConstraint(columnNames = {"country_id", "category_id"}))
@EntityListeners(AuditingEntityListener.class)
public class MonitoringCountryCategoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private CountryEntity country;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private ProductCategoryEntity category;

    @Column(nullable = false)
    private Boolean isActive = true;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "monitoringCountryCategory", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MonitoringSourceEntity> sources = new ArrayList<>();
}
```

**Key Features:**
- Unique constraint on (country_id, category_id)
- Soft delete support (isActive flag)
- JPA Auditing enabled
- Cascade operations for sources

---

#### 3.4 MonitoringSourceEntity (`monitoring_source` table)

**File:** `src/main/java/com/airegtracer/app/entity/MonitoringSourceEntity.java`

```java
@Entity
@Table(name = "monitoring_source")
public class MonitoringSourceEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "monitoring_cc_id")
    private MonitoringCountryCategoryEntity monitoringCountryCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MonitoringSourceType type;

    @Column(length = 200)
    private String name;

    @Column(length = 500)
    private String value;  // URL or file path
}

enum MonitoringSourceType {
    URL, PDF, RSS, API
}
```

---

### 4. Admin Repositories (4 Repositories)

#### 4.1 AllowedCountryRepository

```java
public interface AllowedCountryRepository extends JpaRepository<AllowedCountryEntity, Long> {
    boolean existsByCountryName(String countryName);
    List<AllowedCountryEntity> findAll();
    Optional<AllowedCountryEntity> findById(Long id);
}
```

---

#### 4.2 AllowedCategoryRepository

```java
public interface AllowedCategoryRepository extends JpaRepository<AllowedCategoryEntity, Long> {
    boolean existsByCategoryName(String categoryName);
    List<AllowedCategoryEntity> findAll();
    Optional<AllowedCategoryEntity> findById(Long id);
}
```

---

#### 4.3 MonitoringCountryCategoryRepository

```java
public interface MonitoringCountryCategoryRepository extends JpaRepository<MonitoringCountryCategoryEntity, Long> {
    @Query("SELECT mcc FROM MonitoringCountryCategoryEntity mcc " +
           "LEFT JOIN FETCH mcc.country " +
           "LEFT JOIN FETCH mcc.category")
    List<MonitoringCountryCategoryEntity> findAllWithCountryAndCategory();

    @Query("SELECT mcc FROM MonitoringCountryCategoryEntity mcc " +
           "LEFT JOIN FETCH mcc.country " +
           "LEFT JOIN FETCH mcc.category " +
           "WHERE mcc.isActive = true")
    List<MonitoringCountryCategoryEntity> findAllActiveWithCountryAndCategory();

    boolean existsByCountryAndCategory(CountryEntity country, ProductCategoryEntity category);

    List<MonitoringCountryCategoryEntity> findByCountry_Id(Long countryId);

    Optional<MonitoringCountryCategoryEntity> findByCountry_IdAndCategory_Id(Long countryId, Long categoryId);
}
```

**Key Features:**
- Fetch join to prevent N+1 problem
- Supports active/inactive filtering

---

#### 4.4 MonitoringSourceRepository

```java
public interface MonitoringSourceRepository extends JpaRepository<MonitoringSourceEntity, Long> {
    List<MonitoringSourceEntity> findByMonitoringCountryCategory_Id(Long monitoringCcId);
    void deleteById(Long id);
}
```

---

### 5. Security Configuration

#### 5.1 SecurityConfig

**File:** `src/main/java/com/airegtracer/app/config/SecurityConfig.java`

**Security Rules:**
```java
http
    .csrf(csrf -> csrf.disable())
    .authorizeHttpRequests(auth -> auth
        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
        .requestMatchers("/actuator/**").permitAll()
        .requestMatchers("/api/login").permitAll()
        .requestMatchers("/", "/css/**", "/js/**").permitAll()
        .requestMatchers("/api/admin/**").authenticated()  // ← ADMIN PROTECTION
        .anyRequest().permitAll()
    )
    .sessionManagement(session -> session
        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
    )
    .addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class);
```

**Key Features:**
- All `/api/admin/**` endpoints require JWT authentication
- JWT-based stateless authentication (no sessions)
- CORS enabled
- CSRF disabled (REST API)

**⚠️ Security Issues:**
- `/api/countries/**` and `/api/products/**` are NOT protected
- Anyone can create/delete countries and products without authentication

---

#### 5.2 JwtTokenProvider

**File:** `src/main/java/com/airegtracer/app/jwt/JwtTokenProvider.java`

**Functions:**
```java
String createToken(String username, String role)
boolean validateToken(String token)
String getUsername(String token)
Authentication getAuthentication(String token)
String resolveToken(String bearerToken)
```

**Configuration:**
```yaml
jwt:
  secret: ${JWT_SECRET:your-secret-key-here-change-in-production}  # ⚠️ HARDCODED
  expiration: ${JWT_EXPIRATION:3600000}  # 1 hour
```

**Algorithm:** HS256

**⚠️ Security Issues:**
- JWT secret is hardcoded in application.yaml
- Default secret key is predictable
- Should be moved to environment variables

---

#### 5.3 UserDetailsConfig

**File:** `src/main/java/com/airegtracer/app/config/UserDetailsConfig.java`

**User Configuration:**
```java
@Bean
public UserDetailsService userDetailsService() {
    UserDetails admin = User.builder()
        .username("admin")
        .password(passwordEncoder().encode("1234"))  // ⚠️ WEAK PASSWORD
        .roles("ADMIN")
        .build();

    return new InMemoryUserDetailsManager(admin);
}
```

**⚠️ Security Issues:**
- Hardcoded admin credentials
- Extremely weak password (`1234`)
- No database-backed user management
- Single user only
- Cannot add/remove users without code changes

---

#### 5.4 AuthController (`/api/login`, `/api/refresh`, `/api/validate`)

**File:** `src/main/java/com/airegtracer/app/jwt/AuthController.java`

**Endpoints:**

| Method | Endpoint | Description | Authentication |
|--------|----------|-------------|----------------|
| POST | `/api/login` | Login and get JWT token | None |
| POST | `/api/refresh` | Refresh JWT token | Required |
| GET | `/api/validate` | Validate JWT token | Required |

**Login Request/Response:**
```java
// Request
{
  "username": "admin",
  "password": "1234"
}

// Response
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "type": "Bearer",
  "username": "admin"
}
```

---

## Security Analysis

### CRITICAL Security Issues (🔴 HIGH Priority)

#### 1. Hardcoded JWT Secret in application.yaml

**Risk:** Anyone with code access can forge tokens

**Current Implementation:**
```yaml
jwt:
  secret: your-secret-key-here-change-in-production
```

**Recommendation:**
```yaml
jwt:
  secret: ${JWT_SECRET}  # Read from environment variable
```

---

#### 2. Hardcoded Admin Password

**Risk:** Extremely weak password, easily guessable

**Current Implementation:**
- **Username:** `admin`
- **Password:** `1234`

**Recommendation:**
- Use strong password (minimum 12 characters, mixed case, numbers, symbols)
- Store credentials in environment variables
- Implement password policy enforcement

---

#### 3. In-Memory User Storage

**Risk:** Cannot add/remove users without code changes

**Current Implementation:**
```java
return new InMemoryUserDetailsManager(admin);
```

**Recommendation:**
- Implement database-backed user management
- Create `UserEntity`, `UserRepository`, `UserDetailsServiceImpl`
- Support multiple admin users
- Add user CRUD endpoints

---

#### 4. No Role-Based Access Control (RBAC)

**Risk:** All authenticated users have full admin access

**Current Implementation:**
```java
.requestMatchers("/api/admin/**").authenticated()  // Only checks authentication
```

**Recommendation:**
```java
// Use @PreAuthorize on sensitive endpoints
@PreAuthorize("hasRole('ADMIN')")
@DeleteMapping("/api/admin/dashboard/countries/{id}")
public void deleteCountry(@PathVariable Long id) { ... }

// Or configure in SecurityConfig
.requestMatchers("/api/admin/**").hasRole("ADMIN")
```

---

#### 5. No Rate Limiting

**Risk:** Brute force attacks on `/api/login`

**Recommendation:**
- Implement rate limiting using Spring Security or Bucket4j
- Limit login attempts to 5 per minute per IP
- Add account lockout after multiple failed attempts

---

#### 6. Unprotected Admin-Level Endpoints

**Risk:** Anyone can create/delete countries and products

**Affected Endpoints:**
```
POST   /api/countries
POST   /api/countries/bulk
DELETE /api/countries/{id}
POST   /api/products
PUT    /api/products/{id}
DELETE /api/products/{id}
POST   /api/attributes
```

**Recommendation:**
- Move these endpoints to `/api/admin/` path
- Apply authentication requirement in SecurityConfig
- Add RBAC with `@PreAuthorize("hasRole('ADMIN')")`

---

### MEDIUM Priority Issues (🟡)

#### 1. JWT Token Never Expires on Refresh

**Issue:** Token refresh always succeeds if token is valid

**Current Implementation:**
```java
@PostMapping("/refresh")
public AuthResponse refresh(@RequestHeader("Authorization") String bearerToken) {
    String token = jwtTokenProvider.resolveToken(bearerToken);
    // Always creates new token if valid
    return new AuthResponse(newToken, "Bearer", username);
}
```

**Recommendation:**
- Implement refresh token with expiration
- Rotate refresh tokens on use
- Store refresh tokens in database with expiration

---

#### 2. No Audit Logging for Admin Actions

**Issue:** Admin operations (create, delete, update) are not logged

**Recommendation:**
- Implement audit trail for compliance
- Log all admin actions with timestamp, user, IP, action type
- Create `AuditLogEntity` and `AuditLogRepository`
- Add `@Audited` annotation or custom AOP

---

#### 3. SQL Injection Risk in ProductService

**Issue:** Uses dynamic SQL with JdbcTemplate

**Current Implementation:**
```java
String sql = "INSERT INTO product (" + String.join(", ", columns) + ") VALUES (" + placeholders + ")";
jdbcTemplate.update(sql, params.toArray());
```

**Mitigation in Place:**
- Attribute name validation: `^[a-zA-Z_][a-zA-Z0-9_]*$`

**Additional Recommendation:**
- Additional input sanitization
- Use PreparedStatement explicitly
- Limit which attributes can be dynamically added

---

#### 4. CORS Configuration Security

**Issue:** Overly permissive CORS configuration

**Current Implementation:**
```java
.allowedHeaders("*")
.allowCredentials(true)  // ⚠️ Dangerous with allowedHeaders("*")
```

**Recommendation:**
```java
.allowedHeaders("Authorization", "Content-Type", "Accept")
.allowCredentials(true)
```

---

### LOW Priority Issues (🟢)

#### 1. Token Storage in localStorage

**Issue:** localStorage is vulnerable to XSS attacks

**Recommendation:**
- Consider using httpOnly cookies for token storage
- Implement Content Security Policy (CSP)

---

#### 2. No HTTPS Enforcement

**Recommendation:**
- Enforce HTTPS in production
- Add `Strict-Transport-Security` header

---

#### 3. Missing Security Headers

**Recommendation:**
- Add security headers:
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY`
  - `X-XSS-Protection: 1; mode=block`
  - `Content-Security-Policy`

---

## Frontend-Backend Discrepancies

### Features in Backend but NOT in Frontend

#### 1. Monitoring Mappings Management (`/api/admin/monitoring-mappings`)

**Available Backend Endpoints:**
- `GET /api/admin/monitoring-mappings` - List all mappings
- `GET /api/admin/monitoring-mappings/active` - List active mappings
- `POST /api/admin/monitoring-mappings` - Create mapping
- `PATCH /api/admin/monitoring-mappings/{id}/toggle` - Toggle active/inactive
- `DELETE /api/admin/monitoring-mappings/{id}` - Delete mapping

**Missing Frontend UI:**
- No page/component to view country × category mappings
- No toggle switch for active/inactive status
- No interface to create new mappings
- No delete button for mappings

**Recommendation:**
- Add new tab in Admin Dashboard: "모니터링 매핑 관리"
- Create `MonitoringMappingForm.vue` component
- Display table with country, category, active status, actions
- Add toggle switch and delete button

---

#### 2. Whitelist Management (`/api/admin/whitelist`)

**Available Backend Endpoints:**
- `POST /api/admin/whitelist/countries` - Add country to whitelist
- `GET /api/admin/whitelist/countries` - List whitelisted countries
- `DELETE /api/admin/whitelist/countries/{id}` - Remove country
- `POST /api/admin/whitelist/categories` - Add category to whitelist
- `GET /api/admin/whitelist/categories` - List whitelisted categories
- `DELETE /api/admin/whitelist/categories/{id}` - Remove category

**Missing Frontend UI:**
- No page/component for whitelist management
- No interface to add/remove countries from whitelist
- No interface to add/remove categories from whitelist

**Recommendation:**
- Add new tab in Admin Dashboard: "화이트리스트 관리"
- Create `WhitelistForm.vue` component
- Two sections: Country Whitelist, Category Whitelist
- Display current whitelist items with delete buttons
- Add form to add new items

---

#### 3. FastAPI Test Manual Trigger (`/api/admin/test/fastapi-test`)

**Available Backend Endpoint:**
- `POST /api/admin/test/fastapi-test` - Manually trigger FastAPI test

**Missing Frontend UI:**
- No button to trigger FastAPI test
- No feedback when test is triggered

**Recommendation:**
- Add "개발자 도구" tab in Admin Dashboard
- Add "FastAPI 테스트 실행" button
- Show loading state and success/error feedback

---

#### 4. Product Bulk Upload

**UI Exists but NOT Implemented:**
- ProductForm.vue has bulk upload UI placeholder
- CSV/Excel parsing is not implemented
- No API endpoint for bulk upload

**Recommendation:**
- Implement CSV parsing in frontend
- Create backend endpoint `POST /api/admin/products/bulk`
- Support Excel file upload with Apache POI

---

### Features in Frontend but NOT Fully Implemented in Backend

#### 1. Strategy Management

**Frontend Implementation:**
- `StrategyForm.vue` with upload/list/delete

**Backend Status:**
- Endpoints referenced in frontend (`/api/admin/strategies`) but not confirmed to exist
- Need to verify if StrategyController exists

**Recommendation:**
- Verify backend implementation
- Ensure CRUD endpoints are complete
- Add edit functionality

---

## Recommendations

### Immediate Actions (High Priority)

#### 1. Security Fixes (CRITICAL)

```bash
# Move JWT secret to environment variable
# In .env file
JWT_SECRET=<generate-strong-random-secret-256-bits>
JWT_EXPIRATION=3600000

# In application.yaml
jwt:
  secret: ${JWT_SECRET}
  expiration: ${JWT_EXPIRATION}
```

```bash
# Change admin password
# In .env file
ADMIN_USERNAME=admin
ADMIN_PASSWORD=<generate-strong-password>

# Update UserDetailsConfig.java
@Value("${ADMIN_USERNAME}")
private String adminUsername;

@Value("${ADMIN_PASSWORD}")
private String adminPassword;
```

#### 2. Add Authentication to Unprotected Endpoints

**SecurityConfig.java:**
```java
.requestMatchers("/api/admin/**").authenticated()
.requestMatchers("/api/countries/**").authenticated()  // ADD
.requestMatchers("/api/products/**").authenticated()   // ADD
.requestMatchers("/api/attributes/**").authenticated() // ADD
```

#### 3. Implement Rate Limiting

**Add Bucket4j dependency:**
```gradle
implementation 'com.github.vladimir-bukhtoyarov:bucket4j-core:7.6.0'
```

**Create RateLimitFilter:**
```java
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final Bucket bucket = Bucket.builder()
        .addLimit(Bandwidth.classic(5, Refill.intervally(5, Duration.ofMinutes(1))))
        .build();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) {
        if (request.getRequestURI().equals("/api/login")) {
            if (!bucket.tryConsume(1)) {
                response.setStatus(429); // Too Many Requests
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
```

---

### Medium Priority

#### 1. Database-Backed User Management

**Create UserEntity:**
```java
@Entity
@Table(name = "admin_user")
public class UserEntity {
    @Id @GeneratedValue
    private Long id;

    @Column(unique = true)
    private String username;

    private String password;  // BCrypt encoded

    private String role;

    private Boolean enabled = true;

    private LocalDateTime createdAt;
}
```

**Create User CRUD endpoints:**
```java
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class UserController {
    @PostMapping
    public UserResponse createUser(@RequestBody UserCreateRequest request) { ... }

    @GetMapping
    public List<UserResponse> listUsers() { ... }

    @DeleteMapping("/{id}")
    public void deleteUser(@PathVariable Long id) { ... }
}
```

#### 2. Role-Based Access Control

**Add @PreAuthorize annotations:**
```java
@PreAuthorize("hasRole('ADMIN')")
@DeleteMapping("/api/admin/dashboard/countries/{id}")
public void deleteCountry(@PathVariable Long id) { ... }

@PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
@GetMapping("/api/admin/monitoring-mappings")
public List<MappingDTO> getMappings() { ... }
```

#### 3. Audit Logging

**Create AuditLogEntity:**
```java
@Entity
@Table(name = "audit_log")
public class AuditLogEntity {
    @Id @GeneratedValue
    private Long id;

    private String username;
    private String ipAddress;
    private String action;  // CREATE, UPDATE, DELETE
    private String entityType;  // COUNTRY, PRODUCT, etc.
    private Long entityId;
    private String details;  // JSON
    private LocalDateTime timestamp;
}
```

**Add AOP for automatic logging:**
```java
@Aspect
@Component
public class AuditAspect {
    @AfterReturning("@annotation(Audited)")
    public void logAction(JoinPoint joinPoint) {
        // Log admin action
    }
}
```

---

### Low Priority

#### 1. Frontend Missing Features

- Add "모니터링 매핑 관리" tab with MonitoringMappingForm.vue
- Add "화이트리스트 관리" tab with WhitelistForm.vue
- Implement product bulk upload with CSV parsing

#### 2. API Documentation Update

- Update IndexController endpoints map
- Ensure all admin endpoints are documented in Swagger

#### 3. Integration Tests

**Example test:**
```java
@SpringBootTest
@AutoConfigureMockMvc
class MonitoringControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "ADMIN")
    void testAddSource() throws Exception {
        mockMvc.perform(post("/api/admin/dashboard/sources")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"countryId\": 1, \"categoryId\": 1, \"type\": \"URL\", \"name\": \"Test\", \"value\": \"https://example.com\"}"))
            .andExpect(status().isOk());
    }
}
```

---

## File Path Reference

### Frontend Files

```
C:\workspace\TeamProJect\Grit-front-main\src\
├── admin\
│   ├── api.ts                                    # Admin API wrapper
│   ├── components\
│   │   ├── CountryForm.vue                      # Country + Monitoring management
│   │   ├── ProductForm.vue                      # Product management
│   │   └── StrategyForm.vue                     # Strategy PDF upload
│   └── views\
│       ├── LoginView.vue                        # Admin login
│       └── Adminboardview.vue                   # Admin dashboard
├── router\
│   └── index.ts                                 # Route configuration
├── utils\
│   └── token-refresh.ts                         # JWT token management
└── axios.ts                                     # Axios interceptors
```

---

### Backend Files

```
C:\workspace\TeamProJect\src\main\java\com\airegtracer\app\
├── controller\
│   ├── AdminTestController.java                 # FastAPI test trigger
│   ├── MonitoringMappingController.java         # Country × Category mappings
│   ├── WhitelistController.java                 # Redis validation whitelist
│   ├── MonitoringController.java                # Monitoring source management
│   ├── CountryController.java                   # Country CRUD
│   └── ProductController.java                   # Product CRUD
├── service\
│   ├── WhitelistService.java                    # Whitelist business logic
│   ├── MonitoringMappingService.java            # Mapping management
│   ├── MonitoringService.java                   # Source management
│   ├── CountryService.java                      # Country operations
│   └── ProductService.java                      # Dynamic product attributes
├── entity\
│   ├── AllowedCountryEntity.java                # Whitelist countries
│   ├── AllowedCategoryEntity.java               # Whitelist categories
│   ├── MonitoringCountryCategoryEntity.java     # Monitoring mappings
│   └── MonitoringSourceEntity.java              # Monitoring sources
├── repository\
│   ├── AllowedCountryRepository.java
│   ├── AllowedCategoryRepository.java
│   ├── MonitoringCountryCategoryRepository.java
│   └── MonitoringSourceRepository.java
├── dto\
│   ├── WhitelistDTO.java                        # Whitelist DTOs
│   ├── CountryCategoryMappingDTO.java           # Mapping DTOs
│   ├── MonitoringDTO.java                       # Monitoring DTOs
│   └── CountryDTO.java                          # Country DTOs
├── config\
│   ├── SecurityConfig.java                      # Spring Security configuration
│   └── UserDetailsConfig.java                   # In-memory user configuration
└── jwt\
    ├── JwtTokenProvider.java                    # JWT token generation/validation
    └── AuthController.java                      # Login/refresh/validate endpoints
```

---

## Conclusion

The Grit admin system has a well-structured architecture with comprehensive features for managing countries, products, monitoring sources, and strategies. However, there are several critical security issues that need immediate attention:

1. **Hardcoded credentials** - JWT secret and admin password must be moved to environment variables
2. **Unprotected endpoints** - Several admin-level endpoints lack authentication
3. **No rate limiting** - Login endpoint vulnerable to brute force attacks
4. **In-memory user storage** - Need database-backed user management

Additionally, there are several backend features that are not yet exposed in the frontend UI, including monitoring mappings management and whitelist management.

**Priority Fixes:**
1. Move JWT secret and admin credentials to environment variables
2. Add authentication to `/api/countries/**` and `/api/products/**`
3. Implement rate limiting on `/api/login`
4. Add missing frontend components for monitoring mappings and whitelist management

---

**Document Version:** 1.0
**Last Updated:** 2025-12-12
**Author:** **이정엽** (with AI TOOL)
**Status:** Complete
