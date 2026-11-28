--
-- PostgreSQL database dump
--

\restrict rOzZsRaxTJ5ZktlQOTam973r0D6lYCQ9iIQEHFZpQ4hBz1fehocIhpbaRa0UIlR

-- Dumped from database version 17.10
-- Dumped by pg_dump version 17.10

-- Started on 2026-11-28 12:29:25

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 218 (class 1259 OID 24592)
-- Name: menu_items; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.menu_items (
    id bigint NOT NULL,
    available boolean,
    category character varying(255),
    description character varying(255),
    image_url character varying(255),
    name character varying(255) NOT NULL,
    price double precision NOT NULL,
    restaurant_id bigint NOT NULL
);


ALTER TABLE public.menu_items OWNER TO postgres;

--
-- TOC entry 217 (class 1259 OID 24591)
-- Name: menu_items_id_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

CREATE SEQUENCE public.menu_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER SEQUENCE public.menu_items_id_seq OWNER TO postgres;

--
-- TOC entry 4903 (class 0 OID 0)
-- Dependencies: 217
-- Name: menu_items_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: postgres
--

ALTER SEQUENCE public.menu_items_id_seq OWNED BY public.menu_items.id;


--
-- TOC entry 220 (class 1259 OID 24601)
-- Name: restaurants; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.restaurants (
    id bigint NOT NULL,
    active boolean,
    cuisine character varying(255),
    delivery_time character varying(255),
    description character varying(255),
    image_url character varying(255),
    location character varying(255),
    name character varying(255) NOT NULL,
    rating double precision
);


ALTER TABLE public.restaurants OWNER TO postgres;

--
-- TOC entry 219 (class 1259 OID 24600)
-- Name: restaurants_id_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

CREATE SEQUENCE public.restaurants_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER SEQUENCE public.restaurants_id_seq OWNER TO postgres;

--
-- TOC entry 4904 (class 0 OID 0)
-- Dependencies: 219
-- Name: restaurants_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: postgres
--

ALTER SEQUENCE public.restaurants_id_seq OWNED BY public.restaurants.id;


--
-- TOC entry 4747 (class 2604 OID 24595)
-- Name: menu_items id; Type: DEFAULT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.menu_items ALTER COLUMN id SET DEFAULT nextval('public.menu_items_id_seq'::regclass);


--
-- TOC entry 4748 (class 2604 OID 24604)
-- Name: restaurants id; Type: DEFAULT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.restaurants ALTER COLUMN id SET DEFAULT nextval('public.restaurants_id_seq'::regclass);


--
-- TOC entry 4750 (class 2606 OID 24599)
-- Name: menu_items menu_items_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.menu_items
    ADD CONSTRAINT menu_items_pkey PRIMARY KEY (id);


--
-- TOC entry 4752 (class 2606 OID 24608)
-- Name: restaurants restaurants_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.restaurants
    ADD CONSTRAINT restaurants_pkey PRIMARY KEY (id);


-- Completed on 2026-11-28 12:29:25

--
-- PostgreSQL database dump complete
--

\unrestrict rOzZsRaxTJ5ZktlQOTam973r0D6lYCQ9iIQEHFZpQ4hBz1fehocIhpbaRa0UIlR

