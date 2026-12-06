FROM debian:stable-slim

ARG TIMEZONE

RUN apt-get update \
	&& apt-get install -y --no-install-recommends pure-ftpd \
	&& rm -rf /var/lib/apt/lists/* \
	&& ln -snf /usr/share/zoneinfo/$TIMEZONE /etc/localtime \
	&& echo $TIMEZONE > /etc/timezone

COPY run.sh /run.sh

EXPOSE 21

CMD ["/bin/sh", "/run.sh"]
