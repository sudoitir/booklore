# Docker System Requirements for BookLore

## Overview

This document outlines the recommended system requirements for deploying BookLore in Docker for approximately **1000 concurrent users**. These recommendations are based on the application architecture, technology stack, and typical usage patterns.

## Technology Stack

- **Frontend**: Angular 20 (served via Nginx)
- **Backend**: Spring Boot 3.5.1 with Java 25
- **Database**: MariaDB 11.4.5
- **Web Server**: Nginx
- **Container Runtime**: Docker with Docker Compose

## Recommended System Specifications

### For 1000 Concurrent Users

#### Minimum Requirements

| Component | Specification |
|-----------|--------------|
| **CPU** | 8 cores (16 threads) @ 2.5+ GHz |
| **RAM** | 32 GB |
| **Storage** | 500 GB SSD (NVMe recommended) |
| **Network** | 1 Gbps dedicated connection |

#### Recommended Requirements

| Component | Specification |
|-----------|--------------|
| **CPU** | 16 cores (32 threads) @ 3.0+ GHz |
| **RAM** | 64 GB |
| **Storage** | 1+ TB NVMe SSD (RAID 10 for redundancy) |
| **Network** | 10 Gbps dedicated connection |

#### Optimal Requirements (High Performance)

| Component | Specification |
|-----------|--------------|
| **CPU** | 24+ cores (48+ threads) @ 3.5+ GHz |
| **RAM** | 128 GB |
| **Storage** | 2+ TB NVMe SSD (RAID 10) |
| **Network** | 10 Gbps+ dedicated connection |

## Resource Breakdown by Component

### 1. BookLore Application Container

The main application handles PDF/EPUB processing, metadata extraction, thumbnail generation, and API requests.

**Memory Allocation:**
- **Minimum**: 8 GB
- **Recommended**: 16-24 GB
- **JVM Heap**: 12-18 GB (for recommended setup)

**CPU:**
- **Minimum**: 4 cores
- **Recommended**: 8-12 cores
- Heavy PDF/EPUB processing requires significant CPU resources

**Environment Variables for JVM Tuning:**
```bash
JAVA_OPTS="-Xms12g -Xmx18g -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:+UseStringDeduplication -XX:+OptimizeStringConcat"
```

### 2. MariaDB Database Container

The database stores user data, book metadata, reading progress, shelves, and application state.

**Memory Allocation:**
- **Minimum**: 8 GB
- **Recommended**: 16-24 GB
- **InnoDB Buffer Pool**: 60-70% of allocated memory

**CPU:**
- **Minimum**: 4 cores
- **Recommended**: 6-8 cores

**Storage:**
- **Database Size Estimate**: 10-50 GB (depends on library size and user activity)
- **IOPS**: 5000+ IOPS recommended

**MariaDB Configuration Recommendations:**
```ini
innodb_buffer_pool_size = 12G  # 60-70% of allocated RAM
innodb_buffer_pool_instances = 8
innodb_log_file_size = 1G
innodb_flush_log_at_trx_commit = 2
innodb_flush_method = O_DIRECT
max_connections = 500
query_cache_type = 0
query_cache_size = 0
thread_cache_size = 100
table_open_cache = 4000
tmp_table_size = 256M
max_heap_table_size = 256M
```

### 3. Nginx Web Server

Nginx serves the Angular frontend and proxies API requests.

**Memory Allocation:**
- **Minimum**: 1 GB
- **Recommended**: 2-4 GB

**CPU:**
- **Minimum**: 2 cores
- **Recommended**: 4 cores

### 4. Total Resource Summary

| Resource | Minimum | Recommended | Optimal |
|----------|---------|-------------|---------|
| **Total RAM** | 32 GB | 64 GB | 128 GB |
| **Total CPU Cores** | 8 cores | 16 cores | 24+ cores |
| **Total Storage** | 500 GB | 1 TB | 2+ TB |

## Storage Considerations

### Disk Space Planning

For 1000 users with an average library size:

| Data Type | Estimate per User | Total (1000 Users) |
|-----------|------------------|-------------------|
| **Books (PDFs/EPUBs)** | 5-50 GB | 5-50 TB |
| **Thumbnails/Covers** | 100-500 MB | 100-500 GB |
| **Database** | 50-100 MB | 50-100 GB |
| **Application Data** | 10-50 MB | 10-50 GB |
| **BookDrop Buffer** | Variable | 100+ GB buffer |

**Total Storage Needed**:
- **Minimum**: 500 GB (small libraries)
- **Typical**: 5-10 TB (medium libraries)
- **Large Scale**: 50+ TB (extensive collections)

### Storage Performance

- **Type**: NVMe SSD strongly recommended
- **IOPS**: 10,000+ IOPS for database operations
- **Throughput**: 500+ MB/s read/write
- **Redundancy**: RAID 10 recommended for production

## Network Requirements

### Bandwidth Estimates

**Assumptions:**
- Average book size: 10 MB
- Average concurrent downloads: 5-10% of users
- Peak concurrent users: 20-30% of total users

| Scenario | Bandwidth Required |
|----------|-------------------|
| **Normal Load** | 500 Mbps - 1 Gbps |
| **Peak Load** | 2-5 Gbps |
| **Sustained High Load** | 5-10 Gbps |

**Recommended**: 10 Gbps dedicated connection for optimal performance

## Database Connection Pool Configuration

Update the `application.yaml` for production workloads:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 200      # Increased from 10
      minimum-idle: 50             # Increased from 1
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
      connection-test-query: SELECT 1
```

**Calculation**: With 1000 concurrent users and 20% active at any time (200 active connections), pool size of 200 is appropriate.

## Docker Resource Limits

Recommended Docker Compose resource constraints:

```yaml
services:
  booklore:
    deploy:
      resources:
        limits:
          cpus: '12'
          memory: 24G
        reservations:
          cpus: '8'
          memory: 16G

  mariadb:
    deploy:
      resources:
        limits:
          cpus: '8'
          memory: 24G
        reservations:
          cpus: '4'
          memory: 16G
```

## Scaling Strategies

### Horizontal Scaling

For more than 1000 users, consider:

1. **Load Balancer**: Deploy multiple BookLore instances behind a load balancer (Nginx, HAProxy, Traefik)
2. **Database Replication**: Set up MariaDB master-slave replication for read operations
3. **Shared Storage**: Use NFS, GlusterFS, or object storage (S3-compatible) for books
4. **Redis Cache**: Add Redis for session management and caching

### Vertical Scaling

- Increase CPU cores and RAM proportionally
- Upgrade to faster NVMe drives
- Increase database connection pool sizes

## Performance Tuning Recommendations

### 1. Operating System

```bash
# Increase file descriptors
ulimit -n 65536

# Optimize network stack
sysctl -w net.core.somaxconn=4096
sysctl -w net.ipv4.tcp_max_syn_backlog=4096
sysctl -w net.core.netdev_max_backlog=5000

# Increase shared memory for database
sysctl -w kernel.shmmax=68719476736
sysctl -w kernel.shmall=4294967296
```

### 2. Docker Configuration

```json
{
  "storage-driver": "overlay2",
  "log-driver": "json-file",
  "log-opts": {
    "max-size": "100m",
    "max-file": "3"
  },
  "default-ulimits": {
    "nofile": {
      "Name": "nofile",
      "Hard": 64000,
      "Soft": 64000
    }
  }
}
```

### 3. File System

- Use XFS or ext4 for data volumes
- Enable TRIM for SSDs
- Disable access time updates: `noatime,nodiratime`

## Monitoring and Observability

### Key Metrics to Monitor

1. **Application Metrics**:
   - JVM heap usage
   - Request latency (p50, p95, p99)
   - Thread pool utilization
   - Garbage collection frequency/duration

2. **Database Metrics**:
   - Connection pool usage
   - Query performance (slow queries)
   - Cache hit ratio
   - Disk I/O

3. **System Metrics**:
   - CPU utilization
   - Memory usage
   - Disk I/O and latency
   - Network throughput

4. **Container Metrics**:
   - Container restart count
   - Resource throttling events
   - OOM kills

### Recommended Monitoring Stack

- **Metrics**: Prometheus + Grafana
- **Logs**: ELK Stack (Elasticsearch, Logstash, Kibana) or Loki
- **Tracing**: Jaeger or Zipkin
- **Alerting**: AlertManager

## High Availability Considerations

For production deployments requiring high availability:

1. **Multi-node Docker Swarm or Kubernetes cluster**
2. **Database clustering** (MariaDB Galera Cluster)
3. **Redundant storage** (RAID, distributed storage)
4. **Load balancing** with health checks
5. **Automated backups** and disaster recovery plan
6. **Multi-region deployment** (optional, for global users)

## Backup Requirements

### Storage for Backups

- **Database**: 50-100 GB per backup
- **Application Data**: 10-50 GB per backup
- **Retention**: Minimum 7 daily + 4 weekly + 12 monthly backups
- **Total Backup Storage**: 500 GB - 1 TB

### Backup Strategy

```bash
# Daily database backup
0 2 * * * docker exec mariadb mariadb-dump --all-databases | gzip > /backups/db_$(date +\%Y\%m\%d).sql.gz

# Weekly full backup
0 3 * * 0 tar -czf /backups/booklore_full_$(date +\%Y\%m\%d).tar.gz /path/to/booklore/data /path/to/books
```

## Security Considerations

1. **Firewall**: Only expose necessary ports (80, 443)
2. **SSL/TLS**: Use reverse proxy (Nginx, Traefik) with Let's Encrypt
3. **Database**: Keep MariaDB on internal network only
4. **Updates**: Regular security updates for base images
5. **Secrets**: Use Docker secrets or external secret management
6. **User Permissions**: Run containers as non-root users where possible

## Cost Estimates (Cloud Deployment)

### AWS Pricing Example (US East)

| Instance Type | vCPU | RAM | Storage | Monthly Cost |
|--------------|------|-----|---------|--------------|
| **Minimum** | c6i.2xlarge | 8 | 16 GB | 500 GB EBS gp3 | ~$350 |
| **Recommended** | c6i.4xlarge | 16 | 32 GB | 1 TB EBS gp3 | ~$650 |
| **Optimal** | c6i.8xlarge | 32 | 64 GB | 2 TB EBS gp3 | ~$1,200 |

*Note: Prices are approximate and exclude bandwidth, backup storage, and other services.*

### On-Premises Hardware Cost

| Specification | Approximate Cost |
|--------------|-----------------|
| Server (16C/64GB) | $3,000 - $5,000 |
| NVMe SSD (2TB x2) | $500 - $800 |
| Network Equipment | $500 - $1,000 |
| **Total Initial Investment** | **$4,000 - $6,800** |

## Testing and Validation

Before production deployment with 1000 users:

1. **Load Testing**: Use tools like Apache JMeter, Gatling, or k6
   - Simulate 1000+ concurrent users
   - Test peak scenarios (2x expected load)
   - Measure response times and error rates

2. **Stress Testing**: Push beyond capacity to find breaking points

3. **Endurance Testing**: Run at expected load for 24-48 hours

4. **Resource Monitoring**: Validate resource usage under load

## Conclusion

For a production deployment of BookLore serving 1000 concurrent users:

**Recommended Configuration:**
- **CPU**: 16 cores (32 threads)
- **RAM**: 64 GB
- **Storage**: 1-10 TB NVMe SSD (depending on library size)
- **Network**: 1-10 Gbps
- **Operating System**: Ubuntu Server 22.04 LTS or similar

This configuration provides headroom for growth, peak usage, and maintains good performance under load.

## Additional Resources

- [BookLore Documentation](https://booklore-app.github.io/booklore-docs/)
- [Docker Performance Tuning](https://docs.docker.com/config/containers/resource_constraints/)
- [MariaDB Performance Tuning](https://mariadb.com/kb/en/optimization-and-tuning/)
- [Spring Boot Performance](https://spring.io/guides/gs/spring-boot/)

## Support and Questions

For deployment assistance or questions:
- GitHub Issues: https://github.com/adityachandelgit/BookLore/issues
- Discord Community: https://discord.gg/Ee5hd458Uz
