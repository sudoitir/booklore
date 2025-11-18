# BookLore Production Deployment Guide

This directory contains production-ready Docker Compose configurations optimized for deploying BookLore at scale (up to 1000+ concurrent users).

## Files Overview

- **docker-compose.production.yml** - Production Docker Compose configuration with resource limits and performance tuning
- **mariadb-custom.cnf** - Optimized MariaDB configuration for high-concurrency workloads
- **.env.production.example** - Environment variable template for production deployments
- **README-PRODUCTION.md** - This file

## Prerequisites

### System Requirements

For 1000 concurrent users, refer to [DOCKER-SYSTEM-REQUIREMENTS.md](../docs/DOCKER-SYSTEM-REQUIREMENTS.md) for detailed specifications.

**Recommended minimum:**
- CPU: 16 cores (32 threads)
- RAM: 64 GB
- Storage: 1+ TB NVMe SSD
- Network: 1-10 Gbps

### Software Requirements

- Docker Engine 24.0+
- Docker Compose V2
- Linux kernel 5.10+ (for optimal performance)
- 64-bit operating system (Ubuntu 22.04 LTS recommended)

## Quick Start

### 1. Prepare Environment

```bash
# Navigate to the example-docker directory
cd example-docker

# Copy the production environment template
cp .env.production.example .env

# Edit the .env file with your configuration
nano .env  # or use your preferred editor
```

**Important**: Change all default passwords in the `.env` file!

```bash
# Generate strong passwords
openssl rand -base64 32  # Use this for DB_PASSWORD
openssl rand -base64 32  # Use this for MYSQL_ROOT_PASSWORD
```

### 2. Create Required Directories

```bash
# Create volume directories
mkdir -p data books bookdrop mariadb/config heapdumps backups

# Set proper permissions
sudo chown -R 1000:1000 data books bookdrop heapdumps
sudo chown -R 1000:1000 mariadb/config
```

### 3. Configure Security

```bash
# Secure your .env file
chmod 600 .env

# Review and adjust mariadb-custom.cnf if needed
nano mariadb-custom.cnf
```

### 4. Deploy BookLore

```bash
# Pull the latest images
docker compose -f docker-compose.production.yml pull

# Start the services
docker compose -f docker-compose.production.yml up -d

# Check container status
docker compose -f docker-compose.production.yml ps

# View logs
docker compose -f docker-compose.production.yml logs -f
```

### 5. Verify Deployment

```bash
# Check application health
curl http://localhost:6060/actuator/health

# Access BookLore
# Open browser to http://your-server-ip:6060
```

## Configuration Details

### Resource Allocation

The production configuration allocates resources as follows:

| Container | CPU Limit | Memory Limit | CPU Reserved | Memory Reserved |
|-----------|-----------|--------------|--------------|-----------------|
| booklore  | 12 cores  | 24 GB        | 8 cores      | 16 GB           |
| mariadb   | 8 cores   | 24 GB        | 4 cores      | 16 GB           |

**Total:** 20 CPU cores, 48 GB RAM (recommended host: 24+ cores, 64+ GB RAM)

### JVM Tuning

The application container uses optimized JVM settings:

```bash
-Xms12g                          # Initial heap size
-Xmx18g                          # Maximum heap size
-XX:+UseG1GC                     # G1 garbage collector
-XX:MaxGCPauseMillis=200         # Target GC pause time
-XX:+UseStringDeduplication      # Reduce memory for duplicate strings
-XX:+HeapDumpOnOutOfMemoryError  # Generate heap dump on OOM
```

### Database Tuning

Key MariaDB optimizations in `mariadb-custom.cnf`:

- **innodb_buffer_pool_size**: 16GB (adjust based on allocated RAM)
- **max_connections**: 500 (supports high concurrency)
- **innodb_flush_log_at_trx_commit**: 2 (performance vs. durability trade-off)
- **tmp_table_size**: 256MB (large temporary table operations)

## Production Checklist

Before going live, ensure you've completed:

- [ ] Changed all default passwords to strong, unique values
- [ ] Secured `.env` file (chmod 600)
- [ ] Set up SSL/TLS with reverse proxy (Nginx, Traefik, Caddy)
- [ ] Configured firewall to only expose necessary ports
- [ ] Set up automated backups (database + volumes)
- [ ] Configured monitoring (Prometheus, Grafana)
- [ ] Set up log aggregation (optional but recommended)
- [ ] Tested disaster recovery procedures
- [ ] Load tested with expected user count
- [ ] Reviewed and adjusted resource limits based on testing
- [ ] Set up health check monitoring and alerting
- [ ] Configured automated container restarts
- [ ] Documented your deployment and maintenance procedures

## Reverse Proxy Setup (Recommended)

For production, use a reverse proxy with SSL/TLS termination:

### Nginx Example

```nginx
upstream booklore {
    server localhost:6060;
    keepalive 32;
}

server {
    listen 443 ssl http2;
    server_name booklore.example.com;

    ssl_certificate /path/to/fullchain.pem;
    ssl_certificate_key /path/to/privkey.pem;

    # Security headers
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;
    add_header X-Frame-Options "SAMEORIGIN" always;
    add_header X-Content-Type-Options "nosniff" always;

    # Proxy settings
    location / {
        proxy_pass http://booklore;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # Timeouts for large file uploads
        proxy_connect_timeout 600s;
        proxy_send_timeout 600s;
        proxy_read_timeout 600s;
        client_max_body_size 1G;
    }

    # WebSocket support
    location /ws {
        proxy_pass http://booklore;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
    }
}

# Redirect HTTP to HTTPS
server {
    listen 80;
    server_name booklore.example.com;
    return 301 https://$server_name$request_uri;
}
```

### Traefik Example (docker-compose)

```yaml
labels:
  - "traefik.enable=true"
  - "traefik.http.routers.booklore.rule=Host(`booklore.example.com`)"
  - "traefik.http.routers.booklore.entrypoints=websecure"
  - "traefik.http.routers.booklore.tls.certresolver=letsencrypt"
  - "traefik.http.services.booklore.loadbalancer.server.port=6060"
```

## Backup and Recovery

### Automated Backup Script

Create `backup.sh`:

```bash
#!/bin/bash
set -e

BACKUP_DIR="/path/to/backups"
DATE=$(date +%Y%m%d_%H%M%S)

# Backup database
docker exec mariadb mariadb-dump \
    --user=root \
    --password="${MYSQL_ROOT_PASSWORD}" \
    --all-databases \
    --single-transaction \
    --quick \
    --lock-tables=false \
    | gzip > "${BACKUP_DIR}/db_${DATE}.sql.gz"

# Backup application data
tar -czf "${BACKUP_DIR}/data_${DATE}.tar.gz" \
    -C /path/to/booklore/example-docker \
    data

# Backup books (optional, may be very large)
# tar -czf "${BACKUP_DIR}/books_${DATE}.tar.gz" \
#     -C /path/to/booklore/example-docker \
#     books

# Clean old backups (keep 30 days)
find "${BACKUP_DIR}" -name "*.gz" -mtime +30 -delete

echo "Backup completed: ${DATE}"
```

Schedule with cron:

```bash
# Run daily at 2 AM
0 2 * * * /path/to/backup.sh >> /var/log/booklore-backup.log 2>&1
```

### Recovery

```bash
# Restore database
gunzip < /path/to/backup/db_YYYYMMDD_HHMMSS.sql.gz | \
    docker exec -i mariadb mariadb \
    --user=root \
    --password="${MYSQL_ROOT_PASSWORD}"

# Restore application data
tar -xzf /path/to/backup/data_YYYYMMDD_HHMMSS.tar.gz \
    -C /path/to/booklore/example-docker

# Restart containers
docker compose -f docker-compose.production.yml restart
```

## Monitoring

### Health Checks

```bash
# Check container health
docker compose -f docker-compose.production.yml ps

# View container stats
docker stats booklore mariadb

# Check application health endpoint
curl http://localhost:6060/actuator/health

# Check database connectivity
docker exec mariadb mariadb-admin ping -h localhost
```

### Prometheus Metrics (Optional)

Add to your `.env`:

```bash
MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,metrics,prometheus
```

Scrape metrics at: `http://localhost:6060/actuator/prometheus`

## Scaling Beyond 1000 Users

For more than 1000 concurrent users:

### Horizontal Scaling

1. **Deploy multiple BookLore instances** behind a load balancer
2. **Use shared storage** (NFS, GlusterFS, or S3-compatible object storage) for books
3. **Set up MariaDB replication** (master-slave or Galera cluster)
4. **Add Redis** for distributed caching and session management

Example load balancer setup:

```yaml
services:
  booklore-1:
    # ... same config as booklore ...
    container_name: booklore-1

  booklore-2:
    # ... same config as booklore ...
    container_name: booklore-2

  nginx-lb:
    image: nginx:alpine
    volumes:
      - ./nginx-lb.conf:/etc/nginx/nginx.conf:ro
    ports:
      - "80:80"
      - "443:443"
    depends_on:
      - booklore-1
      - booklore-2
```

### Vertical Scaling

Simply increase resources in `docker-compose.production.yml`:

```yaml
deploy:
  resources:
    limits:
      cpus: '24'
      memory: 48G
    reservations:
      cpus: '16'
      memory: 32G
```

## Troubleshooting

### High Memory Usage

```bash
# Check JVM heap usage
docker exec booklore jstat -gc 1

# Generate heap dump
docker exec booklore jmap -dump:live,format=b,file=/app/data/heapdumps/heap.bin 1

# Analyze with VisualVM or Eclipse MAT
```

### Database Connection Issues

```bash
# Check current connections
docker exec mariadb mysql -u root -p${MYSQL_ROOT_PASSWORD} \
    -e "SHOW STATUS LIKE 'Threads_connected';"

# Check max connections
docker exec mariadb mysql -u root -p${MYSQL_ROOT_PASSWORD} \
    -e "SHOW VARIABLES LIKE 'max_connections';"

# View active queries
docker exec mariadb mysql -u root -p${MYSQL_ROOT_PASSWORD} \
    -e "SHOW PROCESSLIST;"
```

### Performance Issues

```bash
# Check slow queries
docker exec mariadb tail -f /var/log/mysql/mariadb-slow.log

# Review container resource usage
docker stats --no-stream

# Check disk I/O
iostat -x 1
```

### Container Crashes

```bash
# View crash logs
docker compose -f docker-compose.production.yml logs booklore --tail=100

# Check for OOM kills
dmesg | grep -i "out of memory"

# Inspect container exit code
docker inspect booklore | grep -i exitcode
```

## Security Best Practices

1. **Keep software updated**: Regularly update Docker images
2. **Use secrets management**: Consider Docker Secrets or HashiCorp Vault
3. **Enable audit logging**: Track user actions and system changes
4. **Implement rate limiting**: Protect against abuse
5. **Regular security scans**: Use tools like Trivy or Clair
6. **Network segmentation**: Keep database on internal network only
7. **Principle of least privilege**: Run containers as non-root when possible

## Support

For questions or issues:

- Documentation: https://booklore-app.github.io/booklore-docs/
- GitHub Issues: https://github.com/adityachandelgit/BookLore/issues
- Discord Community: https://discord.gg/Ee5hd458Uz
- System Requirements: [docs/DOCKER-SYSTEM-REQUIREMENTS.md](../docs/DOCKER-SYSTEM-REQUIREMENTS.md)

## License

BookLore is licensed under GNU GPL v3. See [LICENSE](../LICENSE) for details.
