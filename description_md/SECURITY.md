# Security Alert - Immediate Action Required

## 🔴 Critical Security Issue: Git History Contains Credentials

### Problem
The `.env` file was previously committed to Git history (commits: `fc46aee`, `4039033`, `a7d9db1`, etc.) and contains **sensitive production credentials**:

- Database password: `0719`
- Redis password: `Skala25a!23$`
- Redis host URL (AWS ELB endpoint)

**Status**: Even though `.env` is now in `.gitignore` and deleted from current commits, the credentials remain accessible in Git history.

---

## ⚠️ Immediate Actions Required

### 1. Rotate All Passwords (URGENT - Within 24 hours)
```bash
# Change these passwords immediately:
- MariaDB password for user 'skala'
- Redis password
- Admin password in .env
```

### 2. Clean Git History (Optional - If repository is public)
If this repository has ever been public or shared externally:

**Option A: BFG Repo-Cleaner (Recommended)**
```bash
# Download BFG from: https://rtyley.github.io/bfg-repo-cleaner/
java -jar bfg.jar --delete-files .env
git reflog expire --expire=now --all
git gc --prune=now --aggressive
git push --force
```

**Option B: Git Filter-Repo**
```bash
pip install git-filter-repo
git filter-repo --path .env --invert-paths
git push --force
```

⚠️ **Warning**: Force push will rewrite history. Coordinate with all team members.

### 3. Use AWS Secrets Manager (Recommended for Production)
Instead of `.env` files, use AWS Secrets Manager:

```java
// Example: Retrieve secrets from AWS Secrets Manager
@Configuration
public class SecretsManagerConfig {
    @Bean
    public AWSSecretsManager secretsManager() {
        return AWSSecretsManagerClientBuilder.standard()
            .withRegion("ap-northeast-2")
            .build();
    }
}
```

---

## 🛡️ Current Security Status

### ✅ Implemented Protections
1. `.env` is in `.gitignore` (line 2)
2. `.env.example` created for onboarding
3. Admin password uses BCrypt hashing
4. Hardcoded credentials removed from code

### 🔴 Remaining Vulnerabilities
1. **Git history contains old credentials** - Rotate passwords immediately
2. **No JWT/session management** - Implement Spring Security
3. **No rate limiting** - Add Spring Security rate limiting
4. **No HTTPS enforcement** - Configure SSL/TLS in production

---

## 📋 Security Checklist

- [ ] Rotate MariaDB password (`Skala25a!23$` → new strong password)
- [ ] Rotate Redis password (`Skala25a!23$` → new strong password)
- [ ] Change Admin password from `1234` to strong password
- [ ] (Optional) Clean Git history with BFG/filter-repo
- [ ] Enable AWS Secrets Manager for production
- [ ] Implement Spring Security with JWT
- [ ] Add API rate limiting
- [ ] Enable HTTPS in production
- [ ] Set up AWS WAF for DDoS protection
- [ ] Enable CloudTrail logging
- [ ] Configure security groups to restrict DB/Redis access

---

## 📞 Contact
If you believe credentials have been compromised, contact:
- DevOps team immediately
- AWS support for incident response
- Rotate credentials before investigation

---

**Last Updated**: 2025-11-13
**Severity**: CRITICAL
**Action Required By**: Within 24 hours
