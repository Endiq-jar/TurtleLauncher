FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    HOST=0.0.0.0 \
    PORT=8787
WORKDIR /app
COPY redeem_server.py redeem_campaigns.json ./
RUN python -m pip install --no-cache-dir 'tzdata>=2025.2,<2027' \
    && useradd --system --uid 10001 --home-dir /nonexistent --shell /usr/sbin/nologin redeem \
    && mkdir -p /data && chown redeem:redeem /data
USER 10001:10001
EXPOSE 8787
VOLUME ["/data"]
CMD ["python", "redeem_server.py"]
