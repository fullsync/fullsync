#!/bin/sh
# Serves FTP_USER_HOME to FTP_USER_NAME / FTP_USER_PASS, data connections use FTP_PASSIVE_PORTS on PUBLICHOST.
set -eu

CONFIG_FILE=/etc/proftpd/test.conf

mkdir -p "$FTP_USER_HOME" /run/proftpd
# act as the owner of a mounted directory so files stay accessible to the host
FTP_USER_UID=$(stat -c %u "$FTP_USER_HOME")
if [ "$FTP_USER_UID" -eq 0 ]; then
	adduser -D -H -h "$FTP_USER_HOME" "$FTP_USER_NAME"
	chown "$FTP_USER_NAME" "$FTP_USER_HOME"
else
	adduser -D -H -h "$FTP_USER_HOME" -u "$FTP_USER_UID" "$FTP_USER_NAME"
fi
echo "$FTP_USER_NAME:$FTP_USER_PASS" | chpasswd

cat > "$CONFIG_FILE" <<CONFIG
ServerName "FullSync test"
ServerType standalone
DefaultServer on
User nobody
Group nogroup
RequireValidShell off
DefaultRoot ~
UseReverseDNS off
DelayEngine off
TimesGMT off
MasqueradeAddress $PUBLICHOST
PassivePorts ${FTP_PASSIVE_PORTS%:*} ${FTP_PASSIVE_PORTS#*:}
CONFIG

exec proftpd --nodaemon -c "$CONFIG_FILE"
