# Deploying the server

These steps match Section 4.2 of the thesis. Write down every problem you meet and how you solved it: that goes into Section 4.2 too.

## 1. Rent a server
Any VPS with 2 vCPU, 4 GB RAM and Ubuntu 24.04 is enough. Point a domain or subdomain (for example `api.yourname.kg`) to its IP address.

## 2. Prepare the server
```bash
ssh root@YOUR_SERVER_IP
adduser plantdoc && usermod -aG sudo plantdoc
# log in again as plantdoc, then:
sudo apt update && sudo apt install -y docker.io docker-compose-v2 nginx certbot python3-certbot-nginx git
sudo usermod -aG docker plantdoc   # log out and in again after this
sudo ufw allow OpenSSH && sudo ufw allow 'Nginx Full' && sudo ufw enable
```

## 3. Start the API and database
```bash
git clone https://github.com/YOUR_GITHUB/plant-doctor.git
cd plant-doctor/server
cp .env.example .env
nano .env            # set a long random POSTGRES_PASSWORD
docker compose up -d --build
curl http://127.0.0.1:8000/health      # should print {"status":"ok"}
```

## 4. Nginx and HTTPS
```bash
sudo cp deploy/nginx.conf /etc/nginx/sites-available/plantdoc
sudo nano /etc/nginx/sites-available/plantdoc      # put your domain in server_name
sudo ln -s /etc/nginx/sites-available/plantdoc /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d api.yourname.kg            # free certificate from Let's Encrypt
```
Check in a browser: `https://api.yourname.kg/health`, `https://api.yourname.kg/map`, `https://api.yourname.kg/docs`.

## 5. Daily backup
```bash
chmod +x deploy/backup.sh
crontab -e     # add:  0 3 * * * /home/plantdoc/plant-doctor/server/deploy/backup.sh
```

## 6. Updating
```bash
git pull && docker compose up -d --build
```

## Running locally (for development)
```bash
cd server
pip install -r requirements.txt
python -m pytest -q                       # 14 tests, uses SQLite
uvicorn app.main:app --reload             # http://127.0.0.1:8000/docs
```
