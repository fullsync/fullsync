#!/bin/sh
# Serves FTP_USER_HOME to FTP_USER_NAME / FTP_USER_PASS, data connections use FTP_PASSIVE_PORTS on PUBLICHOST.
set -eu

PASSWD_FILE=/etc/pureftpd.passwd
PUREDB_FILE=/etc/pureftpd.pdb

mkdir -p "$FTP_USER_HOME"
# act as the owner of a mounted directory so files stay accessible to the host; pure-ftpd refuses to act as root
FTP_USER_UID=$(stat -c %u "$FTP_USER_HOME")
if [ "$FTP_USER_UID" -eq 0 ]; then
	useradd -M ftpuser
	chown ftpuser "$FTP_USER_HOME"
else
	useradd -M -u "$FTP_USER_UID" ftpuser
fi

printf '%s\n%s\n' "$FTP_USER_PASS" "$FTP_USER_PASS" | pure-pw useradd "$FTP_USER_NAME" -f "$PASSWD_FILE" -u ftpuser -d "$FTP_USER_HOME"
pure-pw mkdb "$PUREDB_FILE" -f "$PASSWD_FILE"

exec pure-ftpd -l "puredb:$PUREDB_FILE" -E -P "$PUBLICHOST" -p "$FTP_PASSIVE_PORTS"
