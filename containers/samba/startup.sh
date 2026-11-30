#!/bin/sh -e

USERNAME=${SMB_USER_NAME:-default}
PASSWORD=${SMB_USER_PASS:-default}
SHARE_NAME=${SMB_SHARE_NAME:-share}
SHARE_PATH="/${SHARE_NAME}"

user_for_uid() {
	getent passwd "$1" | cut -d: -f1
}

add_user() {
	adduser --no-create-home --disabled-password --gecos "" "$@" >/dev/null
}

mkdir -p "${SHARE_PATH}"

getent passwd "${USERNAME}" >/dev/null || add_user "${USERNAME}"

printf '%s\n%s\n' "${PASSWORD}" "${PASSWORD}" | smbpasswd -s -a "${USERNAME}" >/dev/null

# write as the owner of the share so that the files stay manageable from outside the container
SHARE_OWNER_UID=$(stat -c %u "${SHARE_PATH}")
SHARE_OWNER=$(user_for_uid "${SHARE_OWNER_UID}")
if [ -z "${SHARE_OWNER}" ]; then
	add_user --uid "${SHARE_OWNER_UID}" share-owner
	SHARE_OWNER=$(user_for_uid "${SHARE_OWNER_UID}")
fi

cat > /etc/samba/share.conf <<CONF
[${SHARE_NAME}]
	path = ${SHARE_PATH}
	read only = no
	force user = ${SHARE_OWNER}
CONF

exec /usr/sbin/smbd --foreground --no-process-group --debug-stdout
