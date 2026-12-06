FROM alpine

ARG TIMEZONE

RUN apk add --no-cache proftpd tzdata \
	&& ln -snf /usr/share/zoneinfo/$TIMEZONE /etc/localtime \
	&& echo $TIMEZONE > /etc/timezone

COPY run.sh /run.sh

EXPOSE 21

CMD ["/bin/sh", "/run.sh"]
