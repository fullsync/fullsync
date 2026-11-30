FROM alpine

RUN apk add --no-cache samba

COPY smb.conf /etc/samba/smb.conf

ADD startup.sh /bin/

RUN chmod +x /bin/startup.sh

EXPOSE 445

CMD ["/bin/startup.sh"]
