#!/bin/bash

# BookLore Restore Script for Production
# This script restores backups of the database and application data

set -e

# Configuration
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKUP_DIR="${BACKUP_DIR:-${SCRIPT_DIR}/backups}"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Functions
log_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

log_question() {
    echo -e "${BLUE}[QUESTION]${NC} $1"
}

# Load environment variables
if [ -f "${SCRIPT_DIR}/.env" ]; then
    source "${SCRIPT_DIR}/.env"
else
    log_error ".env file not found!"
    exit 1
fi

# Check if backup directory exists
if [ ! -d "${BACKUP_DIR}" ]; then
    log_error "Backup directory not found: ${BACKUP_DIR}"
    exit 1
fi

# List available backups
log_info "Available backups in ${BACKUP_DIR}:"
echo ""

# Find unique backup dates
BACKUP_DATES=$(find "${BACKUP_DIR}" -name "db_*.sql.gz" | sed 's/.*db_\(.*\)\.sql\.gz/\1/' | sort -r)

if [ -z "${BACKUP_DATES}" ]; then
    log_error "No backups found in ${BACKUP_DIR}"
    exit 1
fi

# Display backups with index
i=1
declare -A BACKUP_MAP
for date in ${BACKUP_DATES}; do
    echo "  [$i] Backup from: $(echo $date | sed 's/\([0-9]\{4\}\)\([0-9]\{2\}\)\([0-9]\{2\}\)_\([0-9]\{2\}\)\([0-9]\{2\}\)\([0-9]\{2\}\)/\1-\2-\3 \4:\5:\6/')"

    # Check what files exist for this backup
    [ -f "${BACKUP_DIR}/db_${date}.sql.gz" ] && echo "      - Database backup found"
    [ -f "${BACKUP_DIR}/data_${date}.tar.gz" ] && echo "      - Application data backup found"
    [ -f "${BACKUP_DIR}/books_${date}.tar.gz" ] && echo "      - Books backup found"
    [ -f "${BACKUP_DIR}/manifest_${date}.txt" ] && echo "      - Manifest available"

    BACKUP_MAP[$i]=$date
    ((i++))
done

echo ""

# Prompt user to select backup
read -p "$(log_question 'Select backup number to restore (or q to quit): ')" SELECTION

if [ "${SELECTION}" = "q" ] || [ "${SELECTION}" = "Q" ]; then
    log_info "Restore cancelled by user"
    exit 0
fi

# Validate selection
if [ -z "${BACKUP_MAP[$SELECTION]}" ]; then
    log_error "Invalid selection!"
    exit 1
fi

SELECTED_DATE="${BACKUP_MAP[$SELECTION]}"
log_info "Selected backup: ${SELECTED_DATE}"

# Display manifest if available
if [ -f "${BACKUP_DIR}/manifest_${SELECTED_DATE}.txt" ]; then
    echo ""
    log_info "Backup manifest:"
    cat "${BACKUP_DIR}/manifest_${SELECTED_DATE}.txt"
    echo ""
fi

# Confirm restoration
log_warn "WARNING: This will overwrite your current data!"
read -p "$(log_question 'Are you sure you want to proceed? (yes/no): ')" CONFIRM

if [ "${CONFIRM}" != "yes" ]; then
    log_info "Restore cancelled by user"
    exit 0
fi

# Stop containers
log_info "Stopping BookLore containers..."
docker compose -f "${SCRIPT_DIR}/docker-compose.production.yml" down

# Restore database
if [ -f "${BACKUP_DIR}/db_${SELECTED_DATE}.sql.gz" ]; then
    log_info "Starting MariaDB container for restore..."
    docker compose -f "${SCRIPT_DIR}/docker-compose.production.yml" up -d mariadb

    log_info "Waiting for MariaDB to be ready..."
    sleep 10

    log_info "Restoring database..."
    if gunzip < "${BACKUP_DIR}/db_${SELECTED_DATE}.sql.gz" | \
        docker exec -i mariadb mysql \
        --user=root \
        --password="${MYSQL_ROOT_PASSWORD}"; then
        log_info "Database restore completed successfully"
    else
        log_error "Database restore failed!"
        exit 1
    fi
else
    log_warn "Database backup not found, skipping..."
fi

# Restore application data
if [ -f "${BACKUP_DIR}/data_${SELECTED_DATE}.tar.gz" ]; then
    log_info "Restoring application data..."

    # Backup existing data
    if [ -d "${SCRIPT_DIR}/data" ]; then
        BACKUP_TIMESTAMP=$(date +%Y%m%d_%H%M%S)
        log_info "Backing up existing data to data.backup.${BACKUP_TIMESTAMP}"
        mv "${SCRIPT_DIR}/data" "${SCRIPT_DIR}/data.backup.${BACKUP_TIMESTAMP}"
    fi

    # Extract backup
    if tar -xzf "${BACKUP_DIR}/data_${SELECTED_DATE}.tar.gz" \
        -C "${SCRIPT_DIR}"; then
        log_info "Application data restore completed successfully"
    else
        log_error "Application data restore failed!"
        # Restore backup if extraction failed
        if [ -d "${SCRIPT_DIR}/data.backup.${BACKUP_TIMESTAMP}" ]; then
            mv "${SCRIPT_DIR}/data.backup.${BACKUP_TIMESTAMP}" "${SCRIPT_DIR}/data"
        fi
        exit 1
    fi
else
    log_warn "Application data backup not found, skipping..."
fi

# Restore books (if exists and user wants to)
if [ -f "${BACKUP_DIR}/books_${SELECTED_DATE}.tar.gz" ]; then
    read -p "$(log_question 'Restore books library? This may take a while (yes/no): ')" RESTORE_BOOKS

    if [ "${RESTORE_BOOKS}" = "yes" ]; then
        log_info "Restoring books library..."

        # Backup existing books
        if [ -d "${SCRIPT_DIR}/books" ]; then
            BACKUP_TIMESTAMP=$(date +%Y%m%d_%H%M%S)
            log_info "Backing up existing books to books.backup.${BACKUP_TIMESTAMP}"
            mv "${SCRIPT_DIR}/books" "${SCRIPT_DIR}/books.backup.${BACKUP_TIMESTAMP}"
        fi

        # Extract backup
        if tar -xzf "${BACKUP_DIR}/books_${SELECTED_DATE}.tar.gz" \
            -C "${SCRIPT_DIR}"; then
            log_info "Books restore completed successfully"
        else
            log_error "Books restore failed!"
            if [ -d "${SCRIPT_DIR}/books.backup.${BACKUP_TIMESTAMP}" ]; then
                mv "${SCRIPT_DIR}/books.backup.${BACKUP_TIMESTAMP}" "${SCRIPT_DIR}/books"
            fi
        fi
    fi
fi

# Start containers
log_info "Starting BookLore containers..."
docker compose -f "${SCRIPT_DIR}/docker-compose.production.yml" up -d

# Wait for services to be ready
log_info "Waiting for services to start..."
sleep 15

# Verify restore
log_info "Verifying restore..."
if docker compose -f "${SCRIPT_DIR}/docker-compose.production.yml" ps | grep -q "Up"; then
    log_info "Containers are running"

    # Check application health
    if curl -s -o /dev/null -w "%{http_code}" http://localhost:${BOOKLORE_PORT:-6060}/actuator/health | grep -q "200"; then
        log_info "Application health check passed"
        echo ""
        log_info "✅ Restore completed successfully!"
        log_info "BookLore is now running with restored data"
        echo ""
    else
        log_warn "Application health check failed - service may still be starting"
        log_info "Check logs with: docker compose -f docker-compose.production.yml logs -f"
    fi
else
    log_error "Containers failed to start!"
    log_info "Check logs with: docker compose -f docker-compose.production.yml logs"
    exit 1
fi

exit 0
