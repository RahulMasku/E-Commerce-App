# E-Commerce Application

Full-stack e-commerce application built with **React + Vite**, **Java + Spring Boot**, **MySQL**, and **Docker Compose**.

## Prerequisites
- Docker & Docker Compose

## Quick Start (Docker)

1. Copy the environment template (if `.env` does not exist):
   ```bash
   cp .env.example .env
   ```
2. Build and start all containers:
   ```bash
   docker compose up --build
   ```
3. Access the services:
   - **Frontend:** http://localhost:3000
   - **Backend Health API:** http://localhost:8080/api/health
   - **MySQL:** `localhost:3306`
